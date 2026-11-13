package com.campus.remarket.review.controller;

import com.campus.remarket.auth.MarketMember;
import com.campus.remarket.review.service.MannerRatingService;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * 매너 평가 폼과 조회 화면을 처리한다. 세션으로 평가자를 확인하여 다른 사람 명의의 평가를 방지한다.
 *
 * <p>HTTP 요청을 해석하는 경계이며, 응답 형식과 세션·권한 검증을 확인하는 곳이다.
 */
@Controller
public class MannerRatingController {
    private final MarketMember member;
    private final MannerRatingService service;
    private final RatingSession session;

    public MannerRatingController(
            MarketMember member, MannerRatingService service, RatingSession session) {
        this.member = member;
        this.service = service;
        this.session = session;
    }

    @PostMapping("/trades/rating")
    public String rate(
            @RequestParam String id,
            @RequestParam String feedback,
            @RequestParam String csrf,
            HttpServletRequest request,
            RedirectAttributes redirect) {
        member.trade(id);
        session.verify(request, csrf);
        service.rate(id, session.actor(request), feedback);
        redirect.addFlashAttribute("ratingSuccess", "매너온도 평가를 저장했습니다.");
        return "redirect:/trades/selectOne?id=" + URLEncoder.encode(id, StandardCharsets.UTF_8);
    }
}
