package com.campus.remarket.review.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 매너 평가 데이터. 평가 거래·참여자·긍정 여부·온도 증감값을 DB와 화면 사이에 전달한다.
 *
 * <p>전달 객체의 값은 권한 증명이 아니다. 쓰기 요청의 작성자와 소속은 서버에서 다시 결정한다.
 */
@Data
public class MannerRatingDto {
    private Long ratingId;
    private String orderId;
    private String reviewerUnisno;
    private String recipientUnisno;
    private String feedback;
    private Integer delta;
    private LocalDateTime createdAt;
}
