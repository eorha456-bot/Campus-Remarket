package com.campus.remarket.freetime.controller;

import com.campus.remarket.auth.MarketMember;
import com.campus.remarket.campus.service.CampusScope;
import com.campus.remarket.freetime.dto.FreeSlotDto;
import com.campus.remarket.freetime.service.FreeTimeService;

import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 학생 공강 시간표 조회·저장 및 상품별 겹치는 공강 매칭 REST API.
 */
@RestController
@RequestMapping("/api/freetime")
public class FreeTimeController {
    private final MarketMember member;
    private final CampusScope scope;
    private final FreeTimeService service;

    public FreeTimeController(MarketMember member, CampusScope scope, FreeTimeService service) {
        this.member = member;
        this.scope = scope;
        this.service = service;
    }

    public record SaveRequest(List<FreeSlotDto> slots) {}

    @GetMapping("/me")
    public FreeTimeService.MyFreeTimeResponse myFreeTime() {
        member.studentKey();
        return service.getMyFreeTime(member.current().getId());
    }

    @PutMapping("/me")
    public FreeTimeService.MyFreeTimeResponse saveMyFreeTime(@RequestBody SaveRequest request) {
        member.studentKey();
        return service.saveMyFreeTime(
                member.current().getId(), request == null ? List.of() : request.slots());
    }

    @GetMapping("/matches/products")
    public FreeTimeService.MatchingProductsResponse matchingProducts() {
        member.studentKey();
        return service.matchingProducts(member.current().getId(), scope.id());
    }

    @GetMapping("/matches/products/{saleId}")
    public FreeTimeService.ProductMatchResponse matchForSale(@PathVariable Long saleId) {
        member.studentKey();
        return service.matchForSale(member.current().getId(), saleId);
    }
}
