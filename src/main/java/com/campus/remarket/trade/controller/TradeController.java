package com.campus.remarket.trade.controller;

import com.campus.remarket.review.controller.RatingSession;

import com.campus.remarket.auth.MarketMember;
import com.campus.remarket.trade.dto.TradeDto;
import com.campus.remarket.review.service.MannerRatingService;
import com.campus.remarket.trade.service.ReservationRequests;
import com.campus.remarket.market.service.SalesService;
import com.campus.remarket.trade.service.TradeService;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/**
 * 직거래 목록·상세와 폼 요청을 처리하는 Thymeleaf 컨트롤러. 참여자 확인 후 거래 서비스를 호출한다.
 *
 * <p>HTTP 요청을 해석하는 경계이며, 응답 형식과 세션·권한 검증을 확인하는 곳이다.
 */
@Controller
@RequestMapping("/trades")
public class TradeController {
    private final MarketMember member;
    private final TradeService service;
    private final SalesService sales;
    private final MannerRatingService ratings;
    private final RatingSession ratingSession;
    private final ReservationRequests reservations;

    public TradeController(
            MarketMember member,
            TradeService service,
            SalesService sales,
            MannerRatingService ratings,
            RatingSession ratingSession,
            ReservationRequests reservations) {
        this.ratings = ratings;
        this.ratingSession = ratingSession;
        this.member = member;
        this.service = service;
        this.sales = sales;
        this.reservations = reservations;
    }

    @GetMapping("/selectAll")
    public String list(Model model) {
        model.addAttribute("list", member.visibleTrades());
        return "trades/selectAll";
    }

    @GetMapping("/selectOne")
    public String detail(@RequestParam String id, Model model, HttpServletRequest request) {
        member.trade(id);
        model.addAttribute("dto", service.selectOne(id));
        model.addAttribute("rating", ratings.state(id, ratingSession.actor(request)));
        model.addAttribute("ratingCsrf", ratingSession.csrf(request));
        model.addAttribute("ratingDemo", false);
        return "trades/selectOne";
    }

    @GetMapping("/insert")
    public String form(@RequestParam Long selno, Model model) {
        var dto = new TradeDto();
        dto.setSelno(selno);
        model.addAttribute("dto", dto);
        model.addAttribute("requestKey", UUID.randomUUID().toString());
        model.addAttribute("sale", sales.selectOne(selno));
        return "trades/form";
    }

    @PostMapping("/insert")
    public String insert(TradeDto dto, @RequestParam(required = false) String requestKey) {
        member.reserve(dto.getSelno());
        dto.setBuyer(member.studentKey());
        var order = reservations.reserve(member.current().getId(), requestKey, dto);
        return "redirect:/trades/selectOne?id=" + order.getOrderId();
    }

    @PostMapping("/cancel")
    public String cancel(@RequestParam String id) {
        member.trade(id);
        service.cancel(id);
        return "redirect:/trades/selectOne?id=" + id;
    }
}
