package com.campus.remarket.shop.dto;

import lombok.Data;

/**
 * 가게 정보 데이터. 업종·학교·소유자·영업 상태·공개 승인 및 동시 수정 확인용 version을 전달한다.
 *
 * <p>전달 객체의 값은 권한 증명이 아니다. 쓰기 요청의 작성자와 소속은 서버에서 다시 결정한다.
 */
@Data
public class ShopDto {
    private Long schoolId;
    private Long version;
    private Long shopId;
    private Long ownerMemberId;
    private String shopname;
    private String shopphone;
    private String address;
    private String photo;
    private java.math.BigDecimal latitude;
    private java.math.BigDecimal longitude;
    private String busino;
    private String ceoname;
    private String busiKind;
    private String bmenu;
    private String reservtime;
    private String busitime;
    private String offday;
    private String specialevent;
    private String sizeandtype;
    private String status;
    private String availablespace;
    private Boolean checked;
}
