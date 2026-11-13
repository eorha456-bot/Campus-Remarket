package com.campus.remarket.review.controller;


import com.campus.remarket.auth.MarketMember;
import com.campus.remarket.review.dto.TradeReviewDto;
import com.campus.remarket.review.service.TradeReviewService;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 거래 후기 JSON API. 로그인 참여자를 확인하고 서비스에 후기 작성·조회·수정을 위임한다.
 *
 * <p>HTTP 요청을 해석하는 경계이며, 응답 형식과 세션·권한 검증을 확인하는 곳이다.
 */
@RestController
@RequestMapping("/api/reviews")
public class TradeReviewApiController {

    private final TradeReviewService reviewService;
    private final MarketMember member;
    private final RatingSession ratingSession;

    public TradeReviewApiController(
            TradeReviewService reviewService, MarketMember member, RatingSession ratingSession) {
        this.member = member;
        this.ratingSession = ratingSession;
        this.reviewService = reviewService;
    }

    /**
     * 매너온도 평가 등록 API POST /api/reviews
     */
    @PostMapping
    public TradeReviewDto submitReview(
            @RequestBody TradeReviewDto dto,
            @RequestHeader(value = "X-CSRF-Token", required = false) String csrf,
            HttpServletRequest request) {
        member.trade(dto.getOrderId());
        ratingSession.verify(request, csrf);
        dto.setReviewerId(member.studentKey());
        return reviewService.submitReview(dto);
    }

    /**
     * 특정 사용자가 받은 후기 목록 조회 API GET /api/reviews/user/{userId}
     */
    @GetMapping("/user/{userId}")
    public List<TradeReviewDto> getUserReviews(@PathVariable String userId) {
        member.studentKey();
        return reviewService.getReviewsForUser(userId);
    }
}
