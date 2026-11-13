package com.campus.remarket.member.dto;

/**
 * 사장이 발급하는 매니저 계정의 입력 데이터. 매니저 생성에 필요한 로그인 정보와 이름을 전달한다.
 *
 * <p>전달 객체의 값은 권한 증명이 아니다. 쓰기 요청의 작성자와 소속은 서버에서 다시 결정한다.
 */
public record ManagerDto(String name, String loginId, String password) {
}
