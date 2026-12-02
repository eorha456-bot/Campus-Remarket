package com.campus.remarket.shop.controller;

import com.campus.remarket.shop.service.ShopPhotos;
import com.campus.remarket.shop.service.ShopReviewService;
import com.campus.remarket.shop.service.ShopService;

import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 공개 가게 목록·상세 JSON API. 현재 사용자가 볼 수 있는 학교와 승인 상태를 반영한다.
 *
 * <p>HTTP 요청을 해석하는 경계이며, 응답 형식과 세션·권한 검증을 확인하는 곳이다.
 */
@RestController
@RequestMapping("/api/shops")
public class ShopApiController {
    private final ShopService service;
    private final ShopReviewService reviewService;

    public ShopApiController(ShopService service, ShopReviewService reviewService) {
        this.service = service;
        this.reviewService = reviewService;
    }

    // 공개 화면에는 가게의 공개 정보만 전송합니다. 비밀번호·사업자 정보는 제외합니다.
    @GetMapping
    public List<Map<String, Object>> selectAll() {
        var ratingStats = reviewService.ratingStatsForCurrentScope();
        return service.selectAll().stream()
                .filter(s -> Boolean.TRUE.equals(s.getChecked()))
                .map(
                        s -> {
                            var stat = ratingStats.get(s.getShopId());
                            Map<String, Object> m = new LinkedHashMap<>();
                            m.put("id", s.getShopId());
                            m.put("title", s.getShopname());
                            m.put("phone", s.getShopphone());
                            m.put("category", s.getBusiKind());
                            m.put("menu", s.getBmenu());
                            m.put("hours", s.getBusitime());
                            m.put("offday", s.getOffday());
                            m.put("event", s.getSpecialevent());
                            m.put("status", s.getStatus());
                            m.put("space", s.getAvailablespace());
                            m.put("photo", ShopPhotos.forDisplay(s));
                            m.put("address", s.getAddress());
                            m.put("latitude", s.getLatitude());
                            m.put("longitude", s.getLongitude());
                            m.put("reviewCount", stat == null ? 0 : stat.getReviewCount());
                            m.put("averageRating", stat == null ? null : stat.getAverageRating());
                            return m;
                        })
                .toList();
    }
}
