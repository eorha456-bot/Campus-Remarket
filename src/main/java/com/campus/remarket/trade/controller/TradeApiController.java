package com.campus.remarket.trade.controller;

import com.campus.remarket.auth.MarketMember;
import com.campus.remarket.trade.dto.TradeDto;
import com.campus.remarket.trade.service.ReservationRequests;
import com.campus.remarket.trade.service.TradeService;

import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 직거래 JSON API. 세션에서 구매자를 정하고 참여자 권한을 확인한 뒤 예약·취소·완료·약속 변경을 요청한다.
 *
 * <p>HTTP 요청을 해석하는 경계이며, 응답 형식과 세션·권한 검증을 확인하는 곳이다.
 */
@RestController
@RequestMapping("/api/trades")
public class TradeApiController {
    private final MarketMember member;
    private final TradeService service;
    private final ReservationRequests reservations;

    public TradeApiController(
            MarketMember member, TradeService service, ReservationRequests reservations) {
        this.member = member;
        this.service = service;
        this.reservations = reservations;
    }

    @GetMapping
    public List<TradeDto> selectAll() {
        return member.visibleTrades();
    }

    @PostMapping
    public TradeDto insert(
            @RequestBody TradeDto dto,
            @RequestHeader(value = "Idempotency-Key", required = false) String requestKey) {
        member.reserve(dto.getSelno());
        dto.setBuyer(member.studentKey());
        return reservations.reserve(member.current().getId(), requestKey, dto);
    }

    @PostMapping("/{id}/cancel")
    public TradeDto cancel(@PathVariable String id) {
        member.trade(id);
        service.cancel(id);
        return service.selectOne(id);
    }

    @PostMapping("/{id}/complete")
    public TradeDto complete(@PathVariable String id) {
        member.trade(id);
        service.complete(id);
        return service.selectOne(id);
    }

    @PutMapping("/{id}/meeting")
    public TradeDto meeting(@PathVariable String id, @RequestBody TradeDto dto) {
        member.trade(id);
        dto.setOrderId(id);
        service.meeting(dto);
        return service.selectOne(id);
    }
}
