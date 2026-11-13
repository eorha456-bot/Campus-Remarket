package com.campus.remarket.member.controller;


import com.campus.remarket.auth.MarketMember;

import com.campus.remarket.member.dto.MemberView;

import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 기존 학생 마켓 세션과 통합 회원 세션을 연결하는 API. 화면에 현재 회원과 학생 식별 정보를 제공한다.
 *
 * <p>HTTP 요청을 해석하는 경계이며, 응답 형식과 세션·권한 검증을 확인하는 곳이다.
 */
@RestController
public class MemberIntegrationController {
    private final MarketMember member;

    public MemberIntegrationController(MarketMember member) {
        this.member = member;
    }

    @GetMapping("/api/session")
    public Map<String, Object> session() {
        var me = member.current();
        return me == null
                ? Map.of("authenticated", false)
                : Map.of(
                "authenticated",
                true,
                "member",
                MemberView.of(me),
                "actorKey",
                member.key());
    }
}
