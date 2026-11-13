package com.campus.remarket.member.service;

import com.campus.remarket.member.dao.StudentDao;
import com.campus.remarket.member.dto.StudentDto;

import com.campus.remarket.member.model.Member;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * 회원과 기존 MyBatis student 레코드의 연결. 학번 대신 내부 계정 키를 사용하여 학교가 다른 동일 학번을 구분한다.
 *
 * <p>업무 규칙을 변경할 때의 진입점이다. @Transactional 메서드는 DB 변경을 하나의 작업으로 묶는다.
 */
@Service
public class StudentMemberLink {
    private final StudentDao students;

    public StudentMemberLink(StudentDao students) {
        this.students = students;
    }

    @Transactional
    public void link(Member member) {
        if (!member.isStudent()) return;
        if (students.forMember(member.getId()) != null) return;
        // Keep legacy Inha identities; other campuses use the globally unique member ID internally.
        String unisno =
                member.getSchool() != null && !"INHA".equals(member.getSchool().getCampusCode())
                        ? "member:" + member.getId()
                        : member.getLoginId();
        var student = students.lockOne(unisno);
        if (student == null) {
            var fresh = new StudentDto();
            fresh.setUnisno(unisno);
            fresh.setMemberId(member.getId());
            try {
                students.insert(fresh);
            } catch (DuplicateKeyException e) {
                throw collision();
            }
        } else if (!member.getId().equals(student.getMemberId())) {
            // student.unisno is a global PK: do not grant another school's same-number account
            // ownership.
            throw collision();
        }
        // Existing temperature is never reset on repeated login.
    }

    public String key(Member member) {
        var s = students.forMember(member.getId());
        if (s == null) throw new IllegalStateException("학생 회원 연결을 확인해 주세요.");
        return s.getUnisno();
    }

    private ResponseStatusException collision() {
        return new ResponseStatusException(
                HttpStatus.CONFLICT, "이 학번은 다른 회원 또는 기존 학생 정보에 연결되어 있어요. 학교별 학번 정책을 확인해 주세요.");
    }
}
