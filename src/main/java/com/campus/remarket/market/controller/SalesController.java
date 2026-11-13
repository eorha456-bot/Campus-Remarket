package com.campus.remarket.market.controller;

import com.campus.remarket.auth.MarketMember;
import com.campus.remarket.market.dto.SalesDto;
import com.campus.remarket.market.service.SalesService;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * 판매글의 서버 렌더링 화면과 폼 요청을 처리한다. 모델에 데이터를 넣고 Thymeleaf 템플릿 이름을 반환한다.
 *
 * <p>HTTP 요청을 해석하는 경계이며, 응답 형식과 세션·권한 검증을 확인하는 곳이다.
 */
@Controller
@RequestMapping("/sales")
public class SalesController {

    private final MarketMember member;
    private final SalesService service;

    public SalesController(MarketMember member, SalesService service) {
        this.member = member;
        this.service = service;
    }

    @GetMapping("/manage")
    public String manage(Model model) {
        model.addAttribute("list", service.selectAll());
        return "sales/selectAll";
    }

    @GetMapping("/selectOne")
    public String selectOne(@RequestParam Long id, Model model) {
        model.addAttribute("dto", service.selectOne(id));
        return "sales/selectOne";
    }

    @GetMapping("/insert")
    public String insertForm(Model model) {
        model.addAttribute("dto", new SalesDto());
        model.addAttribute("editing", false);
        return "sales/form";
    }

    @PostMapping("/insert")
    public String insert(SalesDto dto) {
        dto.setSeller(member.studentKey());
        dto.setSellerMemberId(member.current().getId());
        service.insert(dto);
        return "redirect:/sales/selectAll";
    }

    @GetMapping("/update")
    public String updateForm(@RequestParam Long id, Model model) {
        member.sale(id);
        model.addAttribute("dto", service.selectOne(id));
        model.addAttribute("editing", true);
        return "sales/form";
    }

    @PostMapping("/update")
    public String update(SalesDto dto) {
        member.sale(dto.getSelno());
        dto.setSeller(member.studentKey());
        service.update(dto);
        return "redirect:/sales/selectAll";
    }

    @PostMapping("/delete")
    public String delete(@RequestParam Long id) {
        member.sale(id);
        service.delete(id);
        return "redirect:/sales/selectAll";
    }

    @PostMapping("/discount")
    public String discount(@RequestParam Long selno, @RequestParam int rate) {
        member.sale(selno);
        service.startDiscount(selno, rate);
        return "redirect:/sales/selectOne?id=" + selno;
    }

    @PostMapping("/discountEnd")
    public String discountEnd(@RequestParam Long selno) {
        member.sale(selno);
        service.endDiscount(selno);
        return "redirect:/sales/selectOne?id=" + selno;
    }

    @PostMapping("/bump")
    public String bump(@RequestParam Long selno) {
        member.sale(selno);
        service.bump(selno);
        return "redirect:/sales/selectOne?id=" + selno;
    }
}
