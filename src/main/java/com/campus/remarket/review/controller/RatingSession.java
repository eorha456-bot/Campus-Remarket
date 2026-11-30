package com.campus.remarket.review.controller;


import com.campus.remarket.member.service.MemberService;
import com.campus.remarket.member.util.LoginSession;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.http.HttpStatus;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * 평가 화면에서 현재 학생과 CSRF 토큰을 확인하는 공통 보조 객체. 세션의 회원을 학생 식별자로 연결한다.
 *
 * <p>HTTP 요청을 해석하는 경계이며, 응답 형식과 세션·권한 검증을 확인하는 곳이다.
 */
@Component
public class RatingSession {
    private final MemberService members;
    private final HttpSessionCsrfTokenRepository csrfRepository;

    public RatingSession(MemberService members, HttpSessionCsrfTokenRepository csrfRepository) {
        this.members = members;
        this.csrfRepository = csrfRepository;
    }

    public String actor(HttpServletRequest request) {
        var session = request.getSession(false);
        if (session == null || LoginSession.memberId(session) == null) return null;
        var me = members.get(LoginSession.memberId(session));
        if (!me.isStudent()) return null;
        Object unisno = session.getAttribute("loginUnisno");
        return members.actorKey(me).equals(unisno) ? members.actorKey(me) : null;
    }

    public boolean demo(HttpServletRequest request) {
        return false;
    }

    public String csrf(HttpServletRequest request) {
        var token = csrfRepository.loadToken(request);
        if (token == null) {
            token = csrfRepository.generateToken(request);
            csrfRepository.saveToken(token, request, null);
        }
        return token.getToken();
    }

    public void verify(HttpServletRequest request, String provided) {
        var expected = csrfRepository.loadToken(request);
        if (expected == null
                || provided == null
                || !MessageDigest.isEqual(
                expected.getToken().getBytes(StandardCharsets.UTF_8),
                provided.getBytes(StandardCharsets.UTF_8)))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "평가 화면을 다시 열고 제출해 주세요.");
    }
}
