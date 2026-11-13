package com.campus.remarket.trade.dto;

import lombok.Data;

import org.springframework.format.annotation.DateTimeFormat;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 직거래 약속 데이터. 상품·참여자·예약 당시 합의 가격·장소·일시·상태를 전달한다. orderId는 결제 번호가 아닌 거래 식별자다.
 *
 * <p>전달 객체의 값은 권한 증명이 아니다. 쓰기 요청의 작성자와 소속은 서버에서 다시 결정한다.
 */
@Data
public class TradeDto {
    private Long schoolId;
    private String orderId; // 서버가 생성하는 고유 직거래 번호
    private Long selno; // sales 테이블의 상품 번호 (기존 DB 열 이름 유지)
    private String saleName;
    private String buyer;
    private String seller;
    private Integer agreedPrice; // 예약 순간 가격. 이후 상품 할인 종료·가격 변경과 무관하게 유지
    private String status; // RESERVED(예약), COMPLETED(완료), CANCELED(취소)
    private String meetingPlace;

    @DateTimeFormat(pattern = "yyyy-MM-dd'T'HH:mm")
    private LocalDateTime meetingTime;

    private BigDecimal latitude;
    private BigDecimal longitude;
    private LocalDateTime createdAt;

    public boolean isCompleted() {
        return "COMPLETED".equals(status) || "거래완료".equals(status);
    }
}
