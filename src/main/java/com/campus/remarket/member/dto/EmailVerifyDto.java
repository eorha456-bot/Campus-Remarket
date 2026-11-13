package com.campus.remarket.member.dto;

/**
 * 학교 이메일 인증 코드 확인 요청. 검증할 이메일과 사용자가 입력한 코드를 전달한다.
 *
 * <p>전달 객체의 값은 권한 증명이 아니다. 쓰기 요청의 작성자와 소속은 서버에서 다시 결정한다.
 */
public record EmailVerifyDto(String email, String code) {
}
