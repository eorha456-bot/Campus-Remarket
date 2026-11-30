package com.campus.remarket.campus.controller;


import com.campus.remarket.portal.PortalShopDao;
import com.campus.remarket.portal.StaffAccess;
import com.campus.remarket.campus.service.AddressLocator;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.*;

/**
 * 학교 선택과 위치 검색 API. 현재 회원의 학교·주소 검색 결과를 학생 화면이 사용하는 형식으로 반환한다.
 *
 * <p>HTTP 요청을 해석하는 경계이며, 응답 형식과 세션·권한 검증을 확인하는 곳이다.
 */
@RestController
public class LocationController {
    private final AddressLocator locator;
    private final StaffAccess access;
    private final PortalShopDao shops;
    private final com.campus.remarket.portal.ShopChangeDao changes;

    public LocationController(
            AddressLocator locator,
            StaffAccess access,
            PortalShopDao shops,
            com.campus.remarket.portal.ShopChangeDao changes) {
        this.changes = changes;
        this.locator = locator;
        this.access = access;
        this.shops = shops;
    }

    private static final int SEARCH_LIMIT = 30;
    private static final long SEARCH_WINDOW_MS = 60_000L;
    private static final int MAX_TRACKED_IPS = 10_000;
    private final Map<String, Deque<Long>> searchHits =
            new LinkedHashMap<>(128, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, Deque<Long>> eldest) {
                    return size() > MAX_TRACKED_IPS;
                }
            };

    @GetMapping("/api/location/search")
    public Map<String, Object> search(
            @RequestParam String address, jakarta.servlet.http.HttpServletRequest request) {
        String query = address == null ? "" : address.trim();
        if (query.isEmpty() || query.length() > 200)
            throw new IllegalArgumentException("검색할 주소는 1~200자로 입력하세요.");
        enforceSearchLimit(request.getRemoteAddr());
        var p = locator.find(query);
        var r = new LinkedHashMap<String, Object>();
        r.put("configured", locator.ready());
        r.put("found", p != null);
        r.put("point", p);
        r.put(
                "message",
                p != null
                        ? "주소 위치를 찾았습니다."
                        : locator.ready()
                        ? "주소를 찾지 못했습니다. 도로명·지번 주소를 확인하거나 지도에서 직접 지정하세요."
                        : "자동 검색 키가 설정되지 않았습니다. 지도에서 직접 위치를 지정하세요.");
        return r;
    }

    private synchronized void enforceSearchLimit(String ip) {
        String key = (ip == null || ip.isBlank()) ? "unknown" : ip;
        long now = System.currentTimeMillis();
        long cutoff = now - SEARCH_WINDOW_MS;
        var timestamps = searchHits.computeIfAbsent(key, k -> new ArrayDeque<>());
        while (!timestamps.isEmpty() && timestamps.peekFirst() < cutoff) {
            timestamps.pollFirst();
        }
        if (timestamps.size() >= SEARCH_LIMIT) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.TOO_MANY_REQUESTS,
                    "주소 검색 요청이 너무 많습니다. 잠시 후 다시 시도해 주세요.");
        }
        timestamps.addLast(now);
    }

    public record Input(BigDecimal latitude, BigDecimal longitude, Long version, String address) {
    }

    @PutMapping("/api/owner/shop/location")
    @Transactional
    public Map<String, Object> save(
            @RequestBody Input input,
            @RequestHeader(value = "X-CSRF-Token", required = false) String csrf) {
        var owner = access.owner();
        access.verify(csrf);
        AddressLocator.validate(input.latitude(), input.longitude());
        if (input.latitude() == null) throw new IllegalArgumentException("지도에서 위치를 선택하세요.");
        var shop = shops.forOwner(owner.getId());
        if (shop == null) throw new IllegalArgumentException("먼저 가게를 등록하세요.");
        shop = shops.lock(shop.getShopId());
        if (!Objects.equals(shop.getVersion(), input.version()))
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.CONFLICT, "가게 정보가 변경되었습니다. 새로고침하세요.");
        String address = input.address() == null ? shop.getAddress() : input.address().trim();
        if (address != null && address.length() > 200)
            throw new IllegalArgumentException("주소는 200자 이내로 입력하세요.");
        shops.location(shop.getShopId(), input.latitude(), input.longitude(), address);
        String[][] fields = {
                {"address", "주소", shop.getAddress(), address},
                {
                        "latitude",
                        "위도",
                        Objects.toString(shop.getLatitude(), ""),
                        input.latitude().toString()
                },
                {
                        "longitude",
                        "경도",
                        Objects.toString(shop.getLongitude(), ""),
                        input.longitude().toString()
                }
        };
        for (var field : fields) {
            if (Objects.equals(field[2], field[3])) continue;
            var row = new com.campus.remarket.portal.dto.ShopChangeDto();
            row.setShopId(shop.getShopId());
            row.setActorMemberId(owner.getId());
            row.setActorName(owner.getName());
            row.setActorRole("OWNER");
            row.setFieldKey(field[0]);
            row.setFieldLabel(field[1]);
            row.setBeforeValue(Objects.toString(field[2], ""));
            row.setAfterValue(Objects.toString(field[3], ""));
            changes.insert(row);
        }
        return Map.of("saved", true);
    }
}
