package com.campus.remarket.shop.controller;

import com.campus.remarket.shop.dto.ShopReviewSummaryDto;
import com.campus.remarket.shop.service.ShopReviewService;

import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 가게 리뷰 및 AI 리뷰 요약 JSON API.
 */
@RestController
@RequestMapping("/api/shops/{shopId}/reviews")
public class ShopReviewApiController {
    private final ShopReviewService service;

    public ShopReviewApiController(ShopReviewService service) {
        this.service = service;
    }

    public record ReviewInput(Integer rating, List<String> tags, String content) {}

    @GetMapping
    public ShopReviewService.ShopReviewsPayload list(@PathVariable Long shopId) {
        return service.getShopReviews(shopId);
    }

    @PostMapping
    public ShopReviewService.ShopReviewsPayload save(
            @PathVariable Long shopId, @RequestBody ReviewInput input) {
        if (input == null) {
            throw new IllegalArgumentException("리뷰 입력값을 확인해 주세요.");
        }
        return service.saveReview(shopId, input.rating(), input.tags(), input.content());
    }

    @DeleteMapping("/{reviewId}")
    public ShopReviewService.ShopReviewsPayload delete(
            @PathVariable Long shopId, @PathVariable Long reviewId) {
        return service.deleteReview(shopId, reviewId);
    }

    @PostMapping("/summary/refresh")
    public ShopReviewSummaryDto refreshSummary(@PathVariable Long shopId) {
        return service.refreshSummary(shopId);
    }
}
