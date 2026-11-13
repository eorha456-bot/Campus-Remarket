package com.campus.remarket.shop.controller;

import com.campus.remarket.shop.service.ShopPhotos;
import com.campus.remarket.shop.service.ShopService;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

/**
 * 가게의 서버 렌더링 목록·상세·폼 요청을 처리한다. ShopService 결과를 Thymeleaf 모델에 넣는다.
 *
 * <p>HTTP 요청을 해석하는 경계이며, 응답 형식과 세션·권한 검증을 확인하는 곳이다.
 */
@Controller
@RequestMapping("/shops")
public class ShopController {
    private final ShopService service;

    public ShopController(ShopService service) {
        this.service = service;
    }

    @GetMapping("/selectAll")
    public String selectAll() {
        return "redirect:/sales/selectAll#shops";
    }

    @GetMapping("/selectOne")
    public String selectOne(@RequestParam Long id, Model model) {
        var shop = service.selectOne(id);
        if (!Boolean.TRUE.equals(shop.getChecked()))
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.NOT_FOUND, "가게를 찾을 수 없습니다.");
        model.addAttribute("dto", shop);
        model.addAttribute("photo", ShopPhotos.forDisplay(shop));
        return "shops/selectOne";
    }
}
