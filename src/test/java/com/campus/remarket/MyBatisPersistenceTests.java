package com.campus.remarket;

import com.campus.remarket.member.dao.EmailVerificationDao;
import com.campus.remarket.member.dao.SchoolDao;
import com.campus.remarket.member.model.EmailVerification;
import com.campus.remarket.member.model.School;
import com.campus.remarket.member.service.MemberService;

import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 자동 변경 감지를 제거한 후에도 인증 시도 제한과 학교 동시 수정 방지가 DB에서 유지되는지 검증한다.
 */
@SpringBootTest
class MyBatisPersistenceTests {
    @Autowired
    EmailVerificationDao verifications;
    @Autowired
    MemberService members;
    @Autowired
    SchoolDao schools;

    @Test
    void wrongVerificationAttemptsCommitEvenWhenServiceRejectsRequest() {
        String email = "mapper-attempts@inha.edu";
        verifications.save(new EmailVerification(email, "123456", LocalDateTime.now().plusMinutes(5)));
        try {
            for (int attempt = 1; attempt <= 5; attempt++) {
                assertThrows(ResponseStatusException.class, () -> members.verifyCode(email, "000000"));
                assertEquals(attempt, verifications.findTopByEmailOrderByIdDesc(email).orElseThrow().getAttempts());
            }
            // 다섯 번 실패한 뒤에는 올바른 코드도 사용할 수 없다.
            assertThrows(ResponseStatusException.class, () -> members.verifyCode(email, "123456"));
            assertFalse(verifications.findTopByEmailOrderByIdDesc(email).orElseThrow().isVerified());
        } finally {
            verifications.deleteByEmail(email);
        }
    }

    @Test
    void staleSchoolObjectCannotOverwriteNewerVersion() {
        School original = schools.save(new School("Mapper 버전 검증", "테스트", "example.test"));
        try {
            School first = schools.findById(original.getId()).orElseThrow();
            School stale = schools.findById(original.getId()).orElseThrow();
            first.campus("MAPPER_TEST");
            schools.save(first);
            stale.campus("STALE_VALUE");
            assertThrows(OptimisticLockingFailureException.class, () -> schools.save(stale));
            School stored = schools.findById(original.getId()).orElseThrow();
            assertEquals("MAPPER_TEST", stored.getCampusCode());
            assertEquals(1L, stored.getVersion());
        } finally {
            schools.delete(schools.findById(original.getId()).orElseThrow());
        }
    }
}
