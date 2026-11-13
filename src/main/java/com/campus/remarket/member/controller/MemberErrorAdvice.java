package com.campus.remarket.member.controller;

import com.campus.remarket.member.controller.MemberController;

import org.springframework.core.annotation.Order;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

/**
 * 회원 API의 ResponseStatusException을 JSON 오류로 변환한다. 예외의 HTTP 상태를 유지하여 로그인·권한 실패를 전달한다.
 *
 * <p>HTTP 요청을 해석하는 경계이며, 응답 형식과 세션·권한 검증을 확인하는 곳이다.
 */
@Order(-1)
@RestControllerAdvice(assignableTypes = {MemberController.class, MemberIntegrationController.class})
public class MemberErrorAdvice {
    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> status(ResponseStatusException e) {
        return ResponseEntity.status(e.getStatusCode())
                .body(Map.of("message", e.getReason() == null ? "요청을 확인해 주세요." : e.getReason()));
    }
}
