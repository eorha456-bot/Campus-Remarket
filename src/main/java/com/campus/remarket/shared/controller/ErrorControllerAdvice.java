package com.campus.remarket.shared.controller;

import org.springframework.http.HttpStatus;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * 서버 렌더링 화면의 입력·상태 오류를 error 템플릿으로 전달한다. 오류 응답의 HTTP 상태는 400이다.
 *
 * <p>HTTP 요청을 해석하는 경계이며, 응답 형식과 세션·권한 검증을 확인하는 곳이다.
 */
@ControllerAdvice
public class ErrorControllerAdvice {
    @ExceptionHandler({IllegalArgumentException.class, IllegalStateException.class})
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public String invalid(RuntimeException error, Model model) {
        model.addAttribute("message", error.getMessage());
        return "error";
    }
}
