package com.campus.remarket.market.controller;


import com.campus.remarket.auth.MarketMember;
import com.campus.remarket.market.dto.SalesDto;
import com.campus.remarket.market.service.SalesService;

import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 학생 마켓의 상품 JSON API. 로그인한 학생을 기준으로 작성자·학교를 지정하고 본인 상품의 변경만 허용한다.
 *
 * <p>HTTP 요청을 해석하는 경계이며, 응답 형식과 세션·권한 검증을 확인하는 곳이다.
 */
@RestController
@RequestMapping("/api/products")
public class ProductApiController {
    private final MarketMember member;
    private final SalesService service;

    public ProductApiController(MarketMember member, SalesService service) {
        this.member = member;
        this.service = service;
    }

    @GetMapping
    public List<SalesDto> selectAll() {
        return service.selectAll();
    }

    @GetMapping("/{id}")
    public SalesDto selectOne(@PathVariable Long id) {
        return service.selectOne(id);
    }

    @PostMapping
    public SalesDto insert(@RequestBody SalesDto dto) {
        dto.setSeller(member.studentKey());
        dto.setSellerMemberId(member.current().getId());
        service.insert(dto);
        return service.selectOne(dto.getSelno());
    }

    @PutMapping("/{id}")
    public SalesDto update(@PathVariable Long id, @RequestBody SalesDto dto) {
        member.sale(id);
        dto.setSelno(id);
        dto.setSeller(member.studentKey());
        service.update(dto);
        return service.selectOne(id);
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id) {
        member.sale(id);
        service.delete(id);
    }

    public record DiscountInput(int rate) {
    }

    @PostMapping("/{id}/discount")
    public SalesDto discount(@PathVariable Long id, @RequestBody DiscountInput input) {
        member.sale(id);
        service.startDiscount(id, input.rate());
        return service.selectOne(id);
    }

    @PostMapping("/{id}/discount-end")
    public SalesDto discountEnd(@PathVariable Long id) {
        member.sale(id);
        service.endDiscount(id);
        return service.selectOne(id);
    }

    @PostMapping("/{id}/bump")
    public SalesDto bump(@PathVariable Long id) {
        member.sale(id);
        service.bump(id);
        return service.selectOne(id);
    }
}
