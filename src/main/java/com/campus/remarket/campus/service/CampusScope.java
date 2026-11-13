package com.campus.remarket.campus.service;

import com.campus.remarket.member.model.Member;
import com.campus.remarket.member.model.School;
import com.campus.remarket.member.dao.MemberDao;
import com.campus.remarket.member.dao.SchoolDao;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.*;
import org.springframework.web.server.ResponseStatusException;

/**
 * 로그인한 회원의 학교 공개 범위를 정의한다. 객체 검사와 Mapper에 전달하는 학교 식별자가 같은 접근 규칙을 쓰도록 한다.
 *
 * <p>업무 규칙을 변경할 때의 진입점이다. @Transactional 메서드는 DB 변경을 하나의 작업으로 묶는다.
 */
@Service
public class CampusScope {
    private final MemberDao members;
    private final SchoolDao schools;

    public CampusScope(MemberDao members, SchoolDao schools) {
        this.members = members;
        this.schools = schools;
    }

    public Member member() {
        if (!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes a))
            return null;
        var s = a.getRequest().getSession(false);
        if (s == null || !(s.getAttribute("loginMemberId") instanceof Long id)) return null;
        return members.findById(id).orElse(null);
    }

    public boolean admin() {
        var m = member();
        return m != null && m.isAdmin();
    }

    public School school() {
        var m = member();
        if (m != null) {
            if (m.isManager()) m = members.findById(m.getOwnerId()).orElse(null);
            if (m != null && m.getSchool() != null) {
                if (m.getSchool().getCampusCode() == null)
                    throw new ResponseStatusException(HttpStatus.FORBIDDEN, "현재 서비스 대상 학교가 아닙니다.");
                return m.getSchool();
            }
            if (m != null && !m.isAdmin())
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "회원의 소속 학교 정보를 확인해 주세요.");
        }
        return schools.findByCampusCode("INHA")
                .orElseGet(
                        () ->
                                schools.findByName("인하대학교")
                                        .orElseThrow(
                                                () ->
                                                        new ResponseStatusException(
                                                                HttpStatus.NOT_FOUND,
                                                                "서비스 학교가 등록되지 않았습니다.")));
    }

    public long id() {
        return school().getId();
    }

    public boolean visible(Long schoolId) {
        return admin() || schoolId != null && schoolId.equals(id());
    }

    public void require(Long schoolId) {
        if (!visible(schoolId))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "같은 학교의 콘텐츠만 확인할 수 있습니다.");
    }

}
