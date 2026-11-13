package com.campus.remarket.member.model;

/**
 * 회원 권한 열거형. 학생·사장·매니저·관리자의 접근 범위와 기능을 구분한다.
 */
public enum Role {
    STUDENT, // 일반회원(학생): 회원가입 화면에서 "일반회원" 선택
    OWNER, // 사장: 회원가입 화면에서 "사장님" 선택 (사업자번호 필요)
    MANAGER, // 매니저: 회원가입 X, 사장이 로그인해서 "매니저 등록" 화면에서 직접 만듦
    ADMIN // 운영 담당자가 별도로 발급하는 계정
}
