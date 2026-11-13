package com.campus.remarket.portal.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 가게 운영 정보 변경 이력 데이터. 변경자와 변경 전후 값·버전·시각을 전달한다.
 *
 * <p>전달 객체의 값은 권한 증명이 아니다. 쓰기 요청의 작성자와 소속은 서버에서 다시 결정한다.
 */
@Data
public class ShopChangeDto {
    private Long changeId;
    private Long shopId;
    private Long actorMemberId;
    private String actorName;
    private String actorRole;
    private String fieldKey;
    private String fieldLabel;
    private String beforeValue;
    private String afterValue;
    private LocalDateTime changedAt;
}
