package com.campus.remarket.member.controller;

import com.campus.remarket.member.service.MemberProfileService;

import org.springframework.web.bind.annotation.*;

/**
 * 내 프로필 JSON API. 로그인 회원의 정보 조회·수정과 계정 상태를 프로필 서비스에 위임한다.
 *
 * <p>HTTP 요청을 해석하는 경계이며, 응답 형식과 세션·권한 검증을 확인하는 곳이다.
 */
@RestController
public class MemberProfileApiController {
    private final MemberProfileService profiles;

    public MemberProfileApiController(MemberProfileService profiles) {
        this.profiles = profiles;
    }

    @GetMapping("/api/profiles/me")
    public MemberProfileService.Profile me() {
        return profiles.me();
    }

    @GetMapping("/api/products/{id}/seller-profile")
    public MemberProfileService.Profile seller(@PathVariable Long id) {
        return profiles.seller(id);
    }
}
