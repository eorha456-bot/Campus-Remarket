package com.campus.remarket.review.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 거래 후기 데이터. 거래 번호, 작성자·대상자, 평가 내용과 생성 시각을 전달한다.
 *
 * <p>전달 객체의 값은 권한 증명이 아니다. 쓰기 요청의 작성자와 소속은 서버에서 다시 결정한다.
 */
@Data
public class TradeReviewDto {
    private Long reviewId;
    private String orderId;
    private String reviewerId;
    private String targetId;
    private Integer score; // 1 ~ 5
    private String attitude; // 시간엄수, 친절 등 태도 키워드
    private String content; // 상세 후기
    private Integer temperatureDelta; // 온도 변화치 (+5, -8 등)
    private LocalDateTime createdAt;

    // 프론트엔드 반환 편의용 필드
    private Double currentTemperature; // 변경 후 피평가자의 매너온도 (예: 37.0)
    private Double appliedDelta; // 화면 표기용 변화량 (예: +0.5)
}
