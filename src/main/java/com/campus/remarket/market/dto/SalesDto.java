package com.campus.remarket.market.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 판매글 조회·입출력 데이터. 원가와 할인 기간으로 현재 가격을 계산하며 DB 열과 JSON 필드를 연결한다.
 *
 * <p>전달 객체의 값은 권한 증명이 아니다. 쓰기 요청의 작성자와 소속은 서버에서 다시 결정한다.
 */
@Data
public class SalesDto {
    private Long schoolId;
    private Long selno;
    private String seller;
    private Long sellerMemberId;
    private String sellerName;
    private String sellerSchoolName;
    private String category;
    private String name;
    private Integer oprice;
    private Integer buyprice;
    private Integer wishprice;
    private String detail;
    private Integer discount;
    private LocalDateTime starttime;
    private LocalDateTime endtime;
    private LocalDateTime regtime;
    private String status;
    private String photo1;
    private String photo2;
    private String photo3;
    private String location;
    private String icon;
    private BigDecimal sellerTemperature;
    private LocalDateTime bumpedAt;
    private Integer currentPrice;
    private Integer exposurePriority;
    private Boolean freetimeBookingEnabled = Boolean.TRUE;
}
