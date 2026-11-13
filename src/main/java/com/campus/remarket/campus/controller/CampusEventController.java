package com.campus.remarket.campus.controller;


import com.campus.remarket.portal.StaffAccess;
import com.campus.remarket.campus.dto.StudentEvent;
import com.campus.remarket.campus.service.CampusEventService;

import com.campus.remarket.member.model.Member;

import org.springframework.http.HttpStatus;

import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;


import java.util.List;

/**
 * 학교 행사 달력 API. 학생 소속 학교로 조회 범위를 제한하고 날짜·분류·문자열을 검증한 뒤 행사를 저장한다.
 *
 * <p>HTTP 요청을 해석하는 경계이며, 응답 형식과 세션·권한 검증을 확인하는 곳이다.
 */
@RestController
@RequestMapping("/api/campus/events")
public class CampusEventController {
    public record CalendarPage(List<StudentEvent> events, String csrfToken) {
    }

    private final StaffAccess access;
    private final CampusEventService events;

    public CampusEventController(StaffAccess access, CampusEventService events) {
        this.access = access;
        this.events = events;
    }

    @GetMapping
    public CalendarPage list() {
        var student = currentStudent();
        return new CalendarPage(events.list(student.getSchool().getId()), access.csrf());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public StudentEvent create(
            @RequestBody StudentEvent input,
            @RequestHeader(value = "X-CSRF-Token", required = false) String token) {
        var student = currentStudent();
        access.verify(token);
        return events.create(student.getSchool().getId(), student.getId(), input);
    }

    private Member currentStudent() {
        var member = access.current();
        if (!member.isStudent() || member.getSchool() == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "학생 계정으로 학교 행사를 이용해 주세요.");
        }
        return member;
    }


}
