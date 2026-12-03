package com.campus.remarket.shared.controller;

import org.springframework.core.annotation.Order;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.*;

import java.util.Map;

/**
 * 컨트롤러 선택 전 발생하는 multipart 업로드 오류를 JSON으로 변환한다. 용량 초과는 413, 잘못된 첨부는 400으로 응답한다.
 *
 * <p>HTTP 요청을 해석하는 경계이며, 응답 형식과 세션·권한 검증을 확인하는 곳이다.
 */
// Multipart parsing can fail before a controller is selected, so this handler is unscoped.
@Order(-2)
@RestControllerAdvice
public class SignupUploadErrorAdvice {
    @ExceptionHandler(MultipartException.class)
    public ResponseEntity<Map<String, String>> multipart(MultipartException error) {
        boolean large = error instanceof MaxUploadSizeExceededException;
        return ResponseEntity.status(large ? 413 : 400)
                .body(
                        Map.of(
                                "message",
                                large ? "사진 용량이 너무 커서 올릴 수 없어요. 10MB 미만 이미지만 선택해 주세요." : "첨부 파일을 확인한 뒤 다시 시도해 주세요."));
    }
}
