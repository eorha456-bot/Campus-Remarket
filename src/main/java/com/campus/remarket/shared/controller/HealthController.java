package com.campus.remarket.shared.controller;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 클라우드 플랫폼(Render 등)의 배포 상태 점검용 경량 헬스체크 API.
 * 내부 예외·접속 정보는 노출하지 않고 앱 및 DB 응답 가능 여부만 반환한다.
 */
@RestController
public class HealthController {
    private static final Logger log = LoggerFactory.getLogger(HealthController.class);
    private final JdbcTemplate db;

    public HealthController(JdbcTemplate db) {
        this.db = db;
    }

    @GetMapping("/api/health")
    public ResponseEntity<Map<String, String>> health() {
        try {
            Integer ok = db.queryForObject("SELECT 1", Integer.class);
            if (ok != null && ok == 1) {
                return ResponseEntity.ok(Map.of("status", "UP", "database", "UP"));
            }
        } catch (RuntimeException e) {
            log.warn("헬스체크 DB 연결 확인 실패: {}", e.getClass().getSimpleName());
        }
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(Map.of("status", "DOWN", "database", "DOWN"));
    }
}
