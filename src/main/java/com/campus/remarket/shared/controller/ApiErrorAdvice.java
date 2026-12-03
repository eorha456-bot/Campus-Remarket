package com.campus.remarket.shared.controller;

import com.campus.remarket.board.controller.BoardApiController;
import com.campus.remarket.campus.controller.CampusEventController;
import com.campus.remarket.review.controller.MannerRatingApiController;
import com.campus.remarket.member.controller.AccountController;
import com.campus.remarket.review.controller.TradeReviewApiController;
import com.campus.remarket.campus.controller.LocationController;
import com.campus.remarket.campus.controller.CatalogController;
import com.campus.remarket.trade.controller.TradeApiController;
import com.campus.remarket.engagement.controller.EngagementController;
import com.campus.remarket.shop.controller.ShopApiController;
import com.campus.remarket.shop.controller.ShopReviewApiController;
import com.campus.remarket.market.controller.ProductApiController;
import com.campus.remarket.market.controller.ProductPhotoController;
import com.campus.remarket.freetime.controller.FreeTimeController;
import com.campus.remarket.member.controller.MemberProfileApiController;

import org.springframework.core.annotation.Order;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

/**
 * 기능별 REST API의 공통 예외 변환. 입력 오류·접근 오류·DB 무결성 충돌을 HTTP 상태와 JSON 메시지로 전달한다.
 *
 * <p>HTTP 요청을 해석하는 경계이며, 응답 형식과 세션·권한 검증을 확인하는 곳이다.
 */
@Order(0)
@RestControllerAdvice(
        assignableTypes = {
                CampusEventController.class,
                CatalogController.class,
                MemberProfileApiController.class,
                EngagementController.class,
                TradeReviewApiController.class,
                LocationController.class,
                AccountController.class,
                ProductApiController.class,
                ProductPhotoController.class,
                FreeTimeController.class,
                BoardApiController.class,
                TradeApiController.class,
                ShopApiController.class,
                ShopReviewApiController.class,
                IntegrationApiController.class,
                MannerRatingApiController.class,
                com.campus.remarket.notification.NotificationController.class
        })
public class ApiErrorAdvice {
    @ExceptionHandler(org.springframework.dao.DataIntegrityViolationException.class)
    public ResponseEntity<Map<String, String>> conflict() {
        return ResponseEntity.status(409)
                .body(Map.of("message", "이름 또는 서비스 학교가 중복되거나 다른 데이터에서 사용 중입니다."));
    }

    @ExceptionHandler({IllegalArgumentException.class, IllegalStateException.class})
    public ResponseEntity<Map<String, String>> invalid(RuntimeException error) {
        return ResponseEntity.badRequest().body(Map.of("message", error.getMessage()));
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> status(ResponseStatusException error) {
        return ResponseEntity.status(error.getStatusCode())
                .body(
                        Map.of(
                                "message",
                                error.getReason() == null ? "요청을 처리하지 못했습니다." : error.getReason()));
    }
}
