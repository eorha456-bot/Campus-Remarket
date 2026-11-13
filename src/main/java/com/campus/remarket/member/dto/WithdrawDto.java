package com.campus.remarket.member.dto;

/**
 * 회원 탈퇴 확인 요청. 본인 확인에 사용할 비밀번호를 전달한다.
 *
 * <p>전달 객체의 값은 권한 증명이 아니다. 쓰기 요청의 작성자와 소속은 서버에서 다시 결정한다.
 */
public record WithdrawDto(String password) {
}
