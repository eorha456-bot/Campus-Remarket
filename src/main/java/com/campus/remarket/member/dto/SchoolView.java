package com.campus.remarket.member.dto;

import com.campus.remarket.member.model.School;

/**
 * 학교 선택 화면의 공개 응답. 학교 엔티티를 API용 정보로 변환한다.
 *
 * <p>전달 객체의 값은 권한 증명이 아니다. 쓰기 요청의 작성자와 소속은 서버에서 다시 결정한다.
 */
public record SchoolView(
        Long id,
        String name,
        String region,
        String emailDomain,
        String address,
        java.math.BigDecimal latitude,
        java.math.BigDecimal longitude,
        String photo,
        String mapImage) {

    public static SchoolView of(School s) { // Entity → 화면용 모양으로 바꾸기
        return new SchoolView(
                s.getId(),
                s.getName(),
                s.getRegion(),
                s.getEmailDomain(),
                s.getAddress(),
                s.getLatitude(),
                s.getLongitude(),
                s.getPhoto(),
                s.getMapImage());
    }
}
