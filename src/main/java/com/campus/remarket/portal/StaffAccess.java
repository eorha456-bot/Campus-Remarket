package com.campus.remarket.portal;


import com.campus.remarket.member.model.Member;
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
 * 사장·매니저·관리자 API의 세션·역할·CSRF 검증. 요청에서 전달한 회원 식별자 대신 서버 세션을 신뢰한다.
 */
@Component
public class StaffAccess {
    private final HttpServletRequest request;
    private final MemberService members;
    private final HttpSessionCsrfTokenRepository csrfRepository;

    public StaffAccess(
            HttpServletRequest request,
            MemberService members,
            HttpSessionCsrfTokenRepository csrfRepository) {
        this.request = request;
        this.members = members;
        this.csrfRepository = csrfRepository;
    }

    public Member current() {
        var session = request.getSession(false);
        if (session == null || LoginSession.memberId(session) == null)
            throw error(HttpStatus.UNAUTHORIZED, "로그인이 필요합니다.");
        return members.get(LoginSession.memberId(session));
    }

    public Member staff() {
        var me = current();
        if (!me.isOwner() && !me.isManager())
            throw error(HttpStatus.FORBIDDEN, "사장님·매니저 전용 사이트입니다.");
        return me;
    }

    public Member owner() {
        var me = current();
        if (!me.isOwner()) throw error(HttpStatus.FORBIDDEN, "사장님만 변경할 수 있습니다.");
        return me;
    }

    public Member admin() {
        var me = current();
        if (!me.isAdmin()) throw error(HttpStatus.FORBIDDEN, "관리자 전용 사이트입니다.");
        return me;
    }

    public Long ownerId() {
        var me = staff();
        return me.isOwner() ? me.getId() : me.getOwnerId();
    }

    public String csrf() {
        var token = csrfRepository.loadToken(request);
        if (token == null) {
            token = csrfRepository.generateToken(request);
            csrfRepository.saveToken(token, request, null);
        }
        return token.getToken();
    }

    public void verify(String provided) {
        var expected = csrfRepository.loadToken(request);
        if (expected == null
                || provided == null
                || !MessageDigest.isEqual(
                expected.getToken().getBytes(StandardCharsets.UTF_8),
                provided.getBytes(StandardCharsets.UTF_8)))
            throw error(HttpStatus.FORBIDDEN, "화면을 새로고침한 뒤 다시 저장해 주세요.");
    }

    public static ResponseStatusException error(HttpStatus status, String message) {
        return new ResponseStatusException(status, message);
    }
}
