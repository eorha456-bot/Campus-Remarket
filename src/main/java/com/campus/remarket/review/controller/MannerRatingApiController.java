package com.campus.remarket.review.controller;


import com.campus.remarket.auth.MarketMember;
import com.campus.remarket.review.service.MannerRatingService;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.web.bind.annotation.*;

/**
 * 학생 화면의 매너 평가 JSON API. 로그인 사용자와 요청 데이터를 조합해 평가 및 온도 조회를 수행한다.
 *
 * <p>HTTP 요청을 해석하는 경계이며, 응답 형식과 세션·권한 검증을 확인하는 곳이다.
 */
@RestController
@RequestMapping("/api/trades/{id}/rating")
public class MannerRatingApiController {
    public record RatingPage(
            MannerRatingService.RatingState rating, String csrfToken, boolean demo) {
    }

    public record Feedback(String feedback) {
    }

    private final MarketMember member;
    private final MannerRatingService service;
    private final RatingSession session;

    public MannerRatingApiController(
            MarketMember member, MannerRatingService service, RatingSession session) {
        this.member = member;
        this.service = service;
        this.session = session;
    }

    @GetMapping
    public RatingPage state(@PathVariable String id, HttpServletRequest request) {
        member.trade(id);
        return new RatingPage(
                service.state(id, session.actor(request)),
                session.csrf(request),
                session.demo(request));
    }

    @PostMapping
    public RatingPage rate(
            @PathVariable String id,
            @RequestBody Feedback input,
            @RequestHeader(value = "X-CSRF-Token", required = false) String csrf,
            HttpServletRequest request) {
        member.trade(id);
        session.verify(request, csrf);
        return new RatingPage(
                service.rate(id, session.actor(request), input.feedback()),
                session.csrf(request),
                session.demo(request));
    }
}
