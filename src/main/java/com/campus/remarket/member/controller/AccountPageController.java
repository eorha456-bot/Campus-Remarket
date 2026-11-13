package com.campus.remarket.member.controller;

import com.campus.remarket.member.util.LoginSession;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * 로그인·가입·계정 찾기 등 회원 관련 HTML 화면으로 연결하는 페이지 컨트롤러.
 *
 * <p>HTTP 요청을 해석하는 경계이며, 응답 형식과 세션·권한 검증을 확인하는 곳이다.
 */
@Controller
public class AccountPageController {
    @GetMapping("/account.html")
    public String settings(HttpServletRequest request) {
        var s = request.getSession(false);
        return s == null || LoginSession.memberId(s) == null
                ? "redirect:/login.html"
                : "redirect:/mypage.html#security";
    }
}
