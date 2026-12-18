package com.campus.remarket.shop.service;

import com.campus.remarket.auth.MarketMember;
import com.campus.remarket.campus.service.CampusScope;
import com.campus.remarket.member.dao.MemberDao;
import com.campus.remarket.member.model.Member;
import com.campus.remarket.shop.dao.ShopDao;
import com.campus.remarket.shop.dao.ShopReviewDao;
import com.campus.remarket.shop.dto.ShopDto;
import com.campus.remarket.shop.dto.ShopRatingStatDto;
import com.campus.remarket.shop.dto.ShopReviewDto;
import com.campus.remarket.shop.dto.ShopReviewSummaryDto;
import com.campus.remarket.shop.dto.ShopReviewSummaryRecord;
import com.campus.remarket.shared.service.ContentModerationService;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;

/**
 * 가게 리뷰 CRUD와 AI 요약 캐싱을 처리한다.
 *
 * <p>같은 캠퍼스 내 승인된 가게만 리뷰 조회·작성이 가능하며, 리뷰가 변경되면 요약 캐시를 stale로 표시해
 * 불필요한 외부 LLM 호출을 방지한다. 외부 LLM 호출은 DB 트랜잭션 밖에서 수행하고, 캐시 저장은
 * 동시 최초 생성 시에도 PK 충돌 없이 upsert되도록 처리한다.
 */
@Service
public class ShopReviewService {
    public static final List<String> ALLOWED_TAGS =
            List.of("가성비", "양많음", "혼밥추천", "친절함", "청결함", "학생할인", "웨이팅있음", "재방문의사");

    private static final int MAX_TAGS = 3;
    private static final int MIN_CONTENT_LEN = 5;
    private static final int MAX_CONTENT_LEN = 1000;
    private static final Duration REFRESH_COOLDOWN = Duration.ofSeconds(10);

    public record ShopReviewsPayload(
            Long shopId,
            List<String> allowedTags,
            ShopReviewSummaryDto summary,
            List<ShopReviewDto> reviews,
            ShopReviewDto myReview,
            boolean canWrite) {}

    private final ShopDao shopDao;
    private final ShopReviewDao reviewDao;
    private final MemberDao members;
    private final CampusScope scope;
    private final MarketMember marketMember;
    private final ShopReviewAiAnalyzer analyzer;
    private final TransactionTemplate transaction;
    private final ObjectMapper json;
    private final ContentModerationService moderation;

    public ShopReviewService(
            ShopDao shopDao,
            ShopReviewDao reviewDao,
            MemberDao members,
            CampusScope scope,
            MarketMember marketMember,
            ShopReviewAiAnalyzer analyzer,
            TransactionTemplate transaction,
            ObjectMapper json,
            ContentModerationService moderation) {
        this.shopDao = shopDao;
        this.reviewDao = reviewDao;
        this.members = members;
        this.scope = scope;
        this.marketMember = marketMember;
        this.analyzer = analyzer;
        this.transaction = transaction;
        this.json = json;
        this.moderation = moderation;
    }

    public Map<Long, ShopRatingStatDto> ratingStatsForCurrentScope() {
        List<ShopRatingStatDto> stats =
                scope.admin()
                        ? reviewDao.selectAllRatingStats()
                        : reviewDao.selectRatingStatsBySchool(scope.id());
        Map<Long, ShopRatingStatDto> map = new HashMap<>();
        for (ShopRatingStatDto stat : stats) {
            map.put(stat.getShopId(), stat);
        }
        return map;
    }

    public ShopReviewsPayload getShopReviews(Long shopId) {
        Member me = marketMember.current();
        ShopDto shop = requireReadableShop(shopId, me);
        return buildPayload(shop, me, false);
    }

    public ShopReviewsPayload saveReview(
            Long shopId, Integer rating, List<String> tags, String content) {
        Member me = requireStudent();
        ShopDto shop = requireApprovedShopInScope(shopId);

        int normalizedRating = validateRating(rating);
        List<String> normalizedTags = normalizeTags(tags);
        String normalizedContent = validateContent(content);
        moderation.requireCleanText(normalizedContent, "리뷰 내용");

        transaction.executeWithoutResult(
                status -> {
                    members.lockId(me.getId());
                    ShopReviewDto existing = reviewDao.selectByShopAndMember(shopId, me.getId());
                    if (existing == null) {
                        ShopReviewDto created = new ShopReviewDto();
                        created.setShopId(shopId);
                        created.setMemberId(me.getId());
                        created.setAuthorName(me.getName());
                        created.setSchoolName(
                                me.getSchool() == null ? null : me.getSchool().getName());
                        created.setRating(normalizedRating);
                        created.setTagsCsv(joinTags(normalizedTags));
                        created.setContent(normalizedContent);
                        reviewDao.insert(created);
                    } else {
                        existing.setRating(normalizedRating);
                        existing.setTagsCsv(joinTags(normalizedTags));
                        existing.setContent(normalizedContent);
                        reviewDao.update(existing);
                    }
                    reviewDao.markSummaryStale(shopId);
                });

        return buildPayload(shop, me, false);
    }

    public ShopReviewsPayload deleteReview(Long shopId, Long reviewId) {
        Member me = requireLogin();
        ShopDto shop = requireReadableShop(shopId, me);
        transaction.executeWithoutResult(
                status -> {
                    ShopReviewDto existing = reviewDao.selectOne(reviewId);
                    if (existing == null || !shopId.equals(existing.getShopId())) {
                        throw new ResponseStatusException(HttpStatus.NOT_FOUND, "리뷰를 찾을 수 없습니다.");
                    }
                    if (!me.isAdmin() && !me.getId().equals(existing.getMemberId())) {
                        throw new ResponseStatusException(
                                HttpStatus.FORBIDDEN, "본인이 작성한 리뷰만 삭제할 수 있어요.");
                    }
                    reviewDao.delete(reviewId);
                    reviewDao.markSummaryStale(shopId);
                });
        return buildPayload(shop, me, false);
    }

    public ShopReviewSummaryDto refreshSummary(Long shopId) {
        Member me = requireLogin();
        ShopDto shop = requireReadableShop(shopId, me);
        List<ShopReviewDto> reviews = hydrateReviews(reviewDao.selectByShop(shopId), me);
        if (reviews.isEmpty()) {
            transaction.executeWithoutResult(status -> reviewDao.deleteSummary(shopId));
            return null;
        }
        ShopReviewSummaryRecord existing = reviewDao.selectSummary(shopId);
        if (existing != null
                && !existing.isStale()
                && existing.getReviewCount() == reviews.size()
                && existing.getAnalyzedAt() != null
                && Duration.between(existing.getAnalyzedAt(), LocalDateTime.now())
                                .compareTo(REFRESH_COOLDOWN)
                        < 0) {
            return toSummaryDto(existing);
        }
        return analyzeAndCache(shop, reviews);
    }

    private ShopReviewsPayload buildPayload(ShopDto shop, Member me, boolean forceRefresh) {
        List<ShopReviewDto> reviews = hydrateReviews(reviewDao.selectByShop(shop.getShopId()), me);
        ShopReviewSummaryDto summary = resolveSummary(shop, reviews, forceRefresh);
        ShopReviewDto myReview =
                reviews.stream().filter(ShopReviewDto::isMine).findFirst().orElse(null);
        boolean canWrite =
                me != null && me.isStudent() && Boolean.TRUE.equals(shop.getChecked());
        return new ShopReviewsPayload(
                shop.getShopId(), ALLOWED_TAGS, summary, reviews, myReview, canWrite);
    }

    private ShopReviewSummaryDto resolveSummary(
            ShopDto shop, List<ShopReviewDto> reviews, boolean forceRefresh) {
        Long shopId = shop.getShopId();
        if (reviews.isEmpty()) {
            transaction.executeWithoutResult(status -> reviewDao.deleteSummary(shopId));
            return null;
        }
        ShopReviewSummaryRecord cached = reviewDao.selectSummary(shopId);
        if (!forceRefresh
                && cached != null
                && !cached.isStale()
                && cached.getReviewCount() == reviews.size()) {
            return toSummaryDto(cached);
        }
        return analyzeAndCache(shop, reviews);
    }

    private ShopReviewSummaryDto analyzeAndCache(ShopDto shop, List<ShopReviewDto> reviews) {
        var result = analyzer.analyze(shop, reviews);
        ShopReviewSummaryRecord record = new ShopReviewSummaryRecord();
        record.setShopId(shop.getShopId());
        record.setReviewCount(result.reviewCount());
        record.setAverageRating(result.averageRating());
        record.setPositiveRatio(result.positiveRatio());
        record.setSummaryText(result.summary());
        record.setProsJson(writeJsonList(result.pros()));
        record.setConsJson(writeJsonList(result.cons()));
        record.setMenusJson(writeJsonList(result.recommendedMenus()));
        record.setProvider(result.provider());
        record.setModelName(result.modelName());
        record.setStale(false);

        ShopReviewSummaryRecord saved = upsertSummary(record);
        return toSummaryDto(saved != null ? saved : record);
    }

    private ShopReviewSummaryRecord upsertSummary(ShopReviewSummaryRecord record) {
        try {
            return transaction.execute(
                    status -> {
                        if (reviewDao.updateSummary(record) == 0) {
                            reviewDao.insertSummary(record);
                        }
                        ShopReviewSummaryRecord saved = reviewDao.selectSummary(record.getShopId());
                        return saved != null ? saved : record;
                    });
        } catch (DuplicateKeyException race) {
            return transaction.execute(
                    status -> {
                        reviewDao.updateSummary(record);
                        ShopReviewSummaryRecord saved = reviewDao.selectSummary(record.getShopId());
                        return saved != null ? saved : record;
                    });
        }
    }

    private ShopDto requireReadableShop(Long shopId, Member me) {
        ShopDto shop = shopDao.selectOne(shopId);
        if (shop == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "가게를 찾을 수 없습니다.");
        }
        scope.require(shop.getSchoolId());
        boolean isOwnerOrManager =
                me != null
                        && ((me.isOwner() && shopId.equals(me.getShopId()))
                                || (me.isManager()
                                        && shop.getOwnerMemberId() != null
                                        && shop.getOwnerMemberId().equals(me.getOwnerId())));
        if (!Boolean.TRUE.equals(shop.getChecked()) && !scope.admin() && !isOwnerOrManager) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "공개된 가게가 아닙니다.");
        }
        return shop;
    }

    private ShopDto requireApprovedShopInScope(Long shopId) {
        ShopDto shop = shopDao.selectOne(shopId);
        if (shop == null || !Boolean.TRUE.equals(shop.getChecked())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "리뷰를 작성할 수 있는 가게가 아닙니다.");
        }
        scope.require(shop.getSchoolId());
        return shop;
    }

    private Member requireLogin() {
        Member me = marketMember.current();
        if (me == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "로그인이 필요해요.");
        }
        return me;
    }

    private Member requireStudent() {
        Member me = requireLogin();
        if (!me.isStudent()) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "학생 계정으로 로그인한 후 가게 리뷰를 작성할 수 있어요.");
        }
        return me;
    }

    private int validateRating(Integer rating) {
        if (rating == null || rating < 1 || rating > 5) {
            throw new IllegalArgumentException("별점은 1점부터 5점까지 선택해 주세요.");
        }
        return rating;
    }

    private List<String> normalizeTags(List<String> tags) {
        if (tags == null || tags.isEmpty()) return List.of();
        List<String> clean = new ArrayList<>();
        for (String tag : tags) {
            if (tag == null) continue;
            String trimmed = tag.trim();
            if (trimmed.isEmpty()) continue;
            if (!ALLOWED_TAGS.contains(trimmed)) {
                throw new IllegalArgumentException("허용되지 않은 리뷰 태그입니다: " + trimmed);
            }
            if (!clean.contains(trimmed)) {
                clean.add(trimmed);
            }
        }
        if (clean.size() > MAX_TAGS) {
            throw new IllegalArgumentException("태그는 최대 " + MAX_TAGS + "개까지 선택할 수 있어요.");
        }
        return clean;
    }

    private String validateContent(String content) {
        String trimmed = content == null ? "" : content.trim();
        if (trimmed.length() < MIN_CONTENT_LEN) {
            throw new IllegalArgumentException("리뷰 내용은 최소 " + MIN_CONTENT_LEN + "자 이상 입력해 주세요.");
        }
        if (trimmed.length() > MAX_CONTENT_LEN) {
            throw new IllegalArgumentException("리뷰 내용은 " + MAX_CONTENT_LEN + "자 이내로 입력해 주세요.");
        }
        return trimmed;
    }

    private List<ShopReviewDto> hydrateReviews(List<ShopReviewDto> rows, Member me) {
        Long myId = me == null ? null : me.getId();
        for (ShopReviewDto row : rows) {
            row.setTags(splitTags(row.getTagsCsv()));
            row.setMine(myId != null && myId.equals(row.getMemberId()));
            row.setTagsCsv(null);
        }
        return rows;
    }

    private ShopReviewSummaryDto toSummaryDto(ShopReviewSummaryRecord record) {
        ShopReviewSummaryDto dto = new ShopReviewSummaryDto();
        dto.setShopId(record.getShopId());
        dto.setReviewCount(record.getReviewCount());
        dto.setAverageRating(record.getAverageRating());
        dto.setPositiveRatio(record.getPositiveRatio());
        dto.setSummary(record.getSummaryText());
        dto.setPros(readJsonList(record.getProsJson()));
        dto.setCons(readJsonList(record.getConsJson()));
        dto.setRecommendedMenus(readJsonList(record.getMenusJson()));
        dto.setProvider(record.getProvider());
        dto.setModelName(record.getModelName());
        dto.setAiPowered(
                ShopReviewAiAnalyzer.PROVIDER_GEMINI.equals(record.getProvider())
                        || ShopReviewAiAnalyzer.PROVIDER_OPENAI.equals(record.getProvider()));
        dto.setAnalyzedAt(record.getAnalyzedAt() != null ? record.getAnalyzedAt() : LocalDateTime.now());
        return dto;
    }

    private String writeJsonList(List<String> items) {
        try {
            return json.writeValueAsString(items == null ? List.of() : items);
        } catch (Exception e) {
            return "[]";
        }
    }

    private List<String> readJsonList(String raw) {
        if (raw == null || raw.isBlank()) return List.of();
        try {
            var node = json.readTree(raw);
            if (!node.isArray()) return List.of();
            List<String> out = new ArrayList<>();
            for (var item : node) {
                String text = item.asText("").trim();
                if (!text.isEmpty()) out.add(text);
            }
            return out;
        } catch (Exception e) {
            return List.of();
        }
    }

    private static String joinTags(List<String> tags) {
        return tags == null || tags.isEmpty() ? null : String.join(",", tags);
    }

    private static List<String> splitTags(String csv) {
        if (csv == null || csv.isBlank()) return List.of();
        return Arrays.stream(csv.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }
}
