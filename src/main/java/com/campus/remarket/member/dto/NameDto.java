package com.campus.remarket.member.dto;

/**
 * 회원 이름 변경 요청. 서버에서 검증할 새 이름을 전달한다.
 *
 * <p>전달 객체의 값은 권한 증명이 아니다. 쓰기 요청의 작성자와 소속은 서버에서 다시 결정한다.
 */
public record NameDto(String name) {
}
