package com.campus.remarket.portal.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 관리자 작업 이력 데이터. 대상 가게·수행 관리자·작업 종류·메모·발생 시각을 전달한다.
 *
 * <p>전달 객체의 값은 권한 증명이 아니다. 쓰기 요청의 작성자와 소속은 서버에서 다시 결정한다.
 */
@Data
public class AdminActionDto {
    private Long actionId;
    private Long shopId;
    private String shopName;
    private Long actorMemberId;
    private String actorName;
    private String action;
    private String beforeValue;
    private String afterValue;
    private String note;
    private LocalDateTime createdAt;
}
