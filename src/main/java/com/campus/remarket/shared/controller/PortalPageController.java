package com.campus.remarket.shared.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * 학생·사장·관리자 메인 HTML 진입점. 역할별 템플릿을 반환하며 업무 데이터 조회는 각 기능 API가 담당한다.
 *
 * <p>HTTP 요청을 해석하는 경계이며, 응답 형식과 세션·권한 검증을 확인하는 곳이다.
 */
@Controller
public class PortalPageController {
    @GetMapping("/")
    public String home() {
        return "redirect:/react/index.html#/";
    }

    @GetMapping({"/sales/selectAll", "/preview/index.html"})
    public String studentPage() {
        return "pages/student";
    }

    @GetMapping("/owner")
    public String ownerShortcut() {
        return "redirect:/owner/";
    }

    @GetMapping({"/owner/", "/owner/index.html"})
    public String ownerPage() {
        return "pages/owner";
    }

    @GetMapping("/admin")
    public String adminShortcut() {
        return "redirect:/admin/";
    }

    @GetMapping({"/admin/", "/admin/index.html"})
    public String adminPage() {
        return "pages/admin";
    }

    @GetMapping("/manager.html")
    public String managerShortcut() {
        return "redirect:/owner/#managers";
    }
}
