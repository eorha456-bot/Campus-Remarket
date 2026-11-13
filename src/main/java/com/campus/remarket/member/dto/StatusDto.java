package com.campus.remarket.member.dto;

import com.campus.remarket.member.model.StudentStatus;

/**
 * 학생 상태 변경 요청. 재학·졸업 상태를 전달한다.
 *
 * <p>전달 객체의 값은 권한 증명이 아니다. 쓰기 요청의 작성자와 소속은 서버에서 다시 결정한다.
 */
public record StatusDto(StudentStatus studentStatus) {
}
