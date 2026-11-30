package com.campus.remarket.member.service;


import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * 반복된 로그인 실패를 제한하는 메모리 기반 기록. 계정 키별 실패 횟수와 대기 시간을 관리하고 성공 시 기록을 해제한다.
 *
 * <p>업무 규칙을 변경할 때의 진입점이다. @Transactional 메서드는 DB 변경을 하나의 작업으로 묶는다.
 */
@Service
public class LoginAttempts {
    private record Failure(int count, long firstAt) {
    }

    private final Map<String, Failure> failures = new java.util.LinkedHashMap<>();
    private final Clock clock = Clock.systemUTC();
    private static final long WINDOW = 600_000;
    private static final int MAX_ENTRIES = 10_000;

    private String key(String remote, Long school, String login) {
        return remote
                + ":"
                + school
                + ":"
                + (login == null ? "" : login.trim().toLowerCase(Locale.ROOT));
    }

    public synchronized void check(String remote, Long school, String login) {
        long now = clock.millis();
        failures.entrySet().removeIf(entry -> now - entry.getValue().firstAt() >= WINDOW);
        var failure = failures.get(key(remote, school, login));
        if (failure != null && failure.count() >= 5)
            throw new ResponseStatusException(
                    HttpStatus.TOO_MANY_REQUESTS, "로그인 시도가 반복되어 잠시 제한됐어요. 10분 뒤 다시 시도해 주세요.");
    }

    public synchronized void failed(String remote, Long school, String login) {
        long now = clock.millis();
        failures.entrySet().removeIf(entry -> now - entry.getValue().firstAt() >= WINDOW);
        String key = key(remote, school, login);
        var failure = failures.get(key);
        if (failure == null && failures.size() >= MAX_ENTRIES) {
            var oldest = failures.keySet().iterator();
            if (oldest.hasNext()) {
                oldest.next();
                oldest.remove();
            }
        }
        failures.put(
                key,
                failure == null
                        ? new Failure(1, now)
                        : new Failure(failure.count() + 1, failure.firstAt()));
    }

    public synchronized void succeeded(String remote, Long school, String login) {
        failures.remove(key(remote, school, login));
    }
}
