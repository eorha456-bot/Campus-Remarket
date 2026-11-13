package com.campus.remarket.member.model;

/**
 * 학생의 재학·졸업 상태를 나타내는 열거형. 회원 정보와 가입 요청에서 같은 값을 사용한다.
 */
public enum StudentStatus {
    ENROLLED, // 재학생
    GRADUATED // 졸업자 (나중에 "선배 인증 배지"에 활용 가능)
}
