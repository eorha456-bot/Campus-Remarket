package com.campus.remarket.member.dto;

import com.campus.remarket.member.model.StudentStatus;

/**
 * 학생 가입 입력 데이터. 학교·학번·이메일 인증·비밀번호·학생 상태와 연락처를 서비스에 전달한다.
 *
 * <p>전달 객체의 값은 권한 증명이 아니다. 쓰기 요청의 작성자와 소속은 서버에서 다시 결정한다.
 */
public record StudentSignupDto(
        Long schoolId, // 고른 학교 번호
        String studentNo, // 학번 (= 로그인 아이디)
        String password, // 비밀번호 (서비스에서 암호화)
        String name, // 이름
        String email, // 인증 마친 학교 웹메일
        String phone, // 전화번호
        StudentStatus studentStatus // 재학 / 졸업
) {
}
