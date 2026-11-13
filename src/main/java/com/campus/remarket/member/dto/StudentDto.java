package com.campus.remarket.member.dto;

import lombok.Data;

/**
 * 기존 student 테이블의 학생 데이터. 회원 ID·계정 키·학교와 매너 온도를 연결한다.
 *
 * <p>전달 객체의 값은 권한 증명이 아니다. 쓰기 요청의 작성자와 소속은 서버에서 다시 결정한다.
 */
@Data
public class StudentDto {
    private String unisno;
    private Integer temp = 365;
    private Long memberId;
}
