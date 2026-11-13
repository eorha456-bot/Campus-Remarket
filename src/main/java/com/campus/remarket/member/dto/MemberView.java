package com.campus.remarket.member.dto;

import com.campus.remarket.member.model.Member;
import com.campus.remarket.member.model.Role;
import com.campus.remarket.member.model.StudentStatus;

/**
 * 브라우저에 공개할 회원 응답. 엔티티에서 필요한 정보만 선택하여 비밀번호 해시 등 내부 정보를 제외한다.
 *
 * <p>전달 객체의 값은 권한 증명이 아니다. 쓰기 요청의 작성자와 소속은 서버에서 다시 결정한다.
 */
public record MemberView(
        Long id,
        String loginId,
        String name,
        String email,
        String phone,
        Role role,
        StudentStatus studentStatus,
        String schoolName,
        String businessNo,
        boolean admin) {

    public static MemberView of(Member m) { // Entity → 화면용 모양으로 바꾸기
        return new MemberView(
                m.getId(),
                m.getLoginId(),
                m.getName(),
                m.getEmail(),
                m.getPhone(),
                m.getRole(),
                m.getStudentStatus(),
                m.getSchool() == null ? null : m.getSchool().getName(), // 학생만 학교 있음
                m.getBusinessNo(), // 사장만 사업자번호 있음
                m.isAdmin()); // 관리자 메뉴를 보일지 판단
    }
}
