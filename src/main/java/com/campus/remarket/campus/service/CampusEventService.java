package com.campus.remarket.campus.service;

import com.campus.remarket.campus.dto.StudentEvent;

import java.time.LocalDate;
import java.util.List;

import com.campus.remarket.campus.dao.CampusEventDao;
import com.campus.remarket.shared.service.ContentModerationService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 학교 행사 조회·등록의 입력 검증과 SQL. 컨트롤러와 분리하여 학교별 조회와 날짜·길이 규칙을 관리한다.
 *
 * <p>업무 규칙을 변경할 때의 진입점이다. @Transactional 메서드는 DB 변경을 하나의 작업으로 묶는다.
 */
@Service
public class CampusEventService {
    private final CampusEventDao dao;
    private final ContentModerationService moderation;

    public CampusEventService(CampusEventDao dao, ContentModerationService moderation) {
        this.dao = dao;
        this.moderation = moderation;
    }

    /**
     * 같은 학교의 행사만 날짜·등록 순서로 조회한다. schoolId는 로그인한 학생의 소속이다.
     */
    public List<StudentEvent> list(long schoolId) {
        return dao.list(schoolId);
    }

    /**
     * MySQL에서 표현 가능한 날짜와 허용 분류·길이를 검사하고 정규화한 행사를 저장한다.
     */
    @Transactional
    public StudentEvent create(long schoolId, long authorId, StudentEvent input) {
        if (input.start() == null || input.start().getYear() < 1000 || input.start().getYear() > 9999) {
            throw new IllegalArgumentException("행사 날짜를 확인해 주세요.");
        }
        String category = input.category() == null ? "행사" : input.category();
        if (!"행사".equals(category) && !"축제".equals(category)) {
            throw new IllegalArgumentException("행사 종류를 선택해 주세요.");
        }
        var event = new StudentEvent(
                text(input.title(), 100, "행사명"), input.start(), category,
                text(input.location(), 120, "장소"), text(input.audience(), 120, "참여 대상"));
        dao.insert(schoolId, authorId, event);
        return event;
    }

    private String text(String value, int maxLength, String label) {
        String trimmed = value == null ? "" : value.strip();
        if (trimmed.isEmpty() || trimmed.length() > maxLength) {
            throw new IllegalArgumentException(label + " 항목은 1~" + maxLength + "자로 입력해 주세요.");
        }
        moderation.requireCleanText(trimmed, label);
        return trimmed;
    }
}
