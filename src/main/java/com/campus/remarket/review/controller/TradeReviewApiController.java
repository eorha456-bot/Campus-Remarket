package com.campus.remarket.review.controller;


import com.campus.remarket.auth.MarketMember;
import com.campus.remarket.campus.service.CampusScope;
import com.campus.remarket.member.dao.MemberDao;
import com.campus.remarket.member.dao.StudentDao;
import com.campus.remarket.review.dto.TradeReviewDto;
import com.campus.remarket.review.service.TradeReviewService;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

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
    private final StudentDao students;
    private final MemberDao members;
    private final CampusScope scope;

    public TradeReviewApiController(
            TradeReviewService reviewService,
            MarketMember member,
            RatingSession ratingSession,
            StudentDao students,
            MemberDao members,
            CampusScope scope) {
        this.member = member;
        this.ratingSession = ratingSession;
        this.reviewService = reviewService;
        this.students = students;
        this.members = members;
        this.scope = scope;
    }

    /**
     * 매너온도 평가 등록 API POST /api/reviews
     */
    @PostMapping
    public TradeReviewDto submitReview(
            @RequestBody TradeReviewDto dto,
            @RequestHeader(value = "X-CSRF-Token", required = false) String csrf,
            HttpServletRequest request) {
        if (dto == null || dto.getOrderId() == null || dto.getOrderId().isBlank()) {
            throw new IllegalArgumentException("주문번호가 누락되었습니다.");
        }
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
        var student = students.selectOne(userId);
        if (student == null) {
            return List.of();
        }
        if (student.getMemberId() != null) {
            var target = members.findById(student.getMemberId()).orElse(null);
            if (target == null || target.isWithdrawn()) {
                return List.of();
            }
            if (target.getSchool() != null) {
                scope.require(target.getSchool().getId());
            }
        } else if (!scope.admin() && !"INHA".equals(scope.school().getCampusCode())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "같은 학교의 콘텐츠만 확인할 수 있습니다.");
        }
        return reviewService.getReviewsForUser(userId);
    }
}
