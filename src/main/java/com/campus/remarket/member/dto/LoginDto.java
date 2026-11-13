package com.campus.remarket.member.dto;

/**
 * 로그인 요청 데이터. 로그인 ID·비밀번호와 학교 선택 정보를 서버에 전달한다.
 *
 * <p>전달 객체의 값은 권한 증명이 아니다. 쓰기 요청의 작성자와 소속은 서버에서 다시 결정한다.
 */
public record LoginDto(Long schoolId, String loginId, String password, String role) {
}
