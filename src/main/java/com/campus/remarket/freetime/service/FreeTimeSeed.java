package com.campus.remarket.freetime.service;

import com.campus.remarket.freetime.dao.FreeTimeDao;
import com.campus.remarket.freetime.dto.FreeSlotDto;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.Map;

/**
 * 시연용 학생 계정에 현실적인 초기 공강 시간표를 1회만 자동 채워,
 * 배포 직후부터 공강 매칭 필터와 상품 상세 겹치는 공강 추천이 바로 동작하도록 한다.
 */
@Component
public class FreeTimeSeed {
    private static final Logger log = LoggerFactory.getLogger(FreeTimeSeed.class);
    static final String MARKER = "student-free-slots-seed-v1";
    static final String INU_MARKER = "student-free-slots-seed-inu-v1";

    private static final Map<String, List<FreeSlotDto>> DEMO_SCHEDULES =
            Map.of(
                    // 김인하 (메인 시연 학생): 월 11~13, 화 13~15, 수 15~17, 목 10~12, 금 14~16
                    "20261234",
                    List.of(
                            new FreeSlotDto(1, 11),
                            new FreeSlotDto(1, 12),
                            new FreeSlotDto(2, 13),
                            new FreeSlotDto(2, 14),
                            new FreeSlotDto(3, 15),
                            new FreeSlotDto(3, 16),
                            new FreeSlotDto(4, 10),
                            new FreeSlotDto(4, 11),
                            new FreeSlotDto(5, 14),
                            new FreeSlotDto(5, 15)),
                    // 이민수 (인하대 판매자 A): 화 13~15, 목 11~13, 금 13~15 -> 김인하와 화/목/금 겹침
                    "20261231",
                    List.of(
                            new FreeSlotDto(2, 13),
                            new FreeSlotDto(2, 14),
                            new FreeSlotDto(4, 11),
                            new FreeSlotDto(4, 12),
                            new FreeSlotDto(5, 13),
                            new FreeSlotDto(5, 14)),
                    // 박서연 (인하대 판매자 B): 월 12~14, 수 14~16 -> 김인하와 월/수 겹침
                    "20261232",
                    List.of(
                            new FreeSlotDto(1, 12),
                            new FreeSlotDto(1, 13),
                            new FreeSlotDto(3, 14),
                            new FreeSlotDto(3, 15)),
                    // 정송도 (인천대 메인 학생): 화 13~15, 목 11~13
                    "20262001",
                    List.of(
                            new FreeSlotDto(2, 13),
                            new FreeSlotDto(2, 14),
                            new FreeSlotDto(4, 11),
                            new FreeSlotDto(4, 12)));

    private static final Map<String, List<FreeSlotDto>> INU_DEMO_SCHEDULES =
            Map.of(
                    // 정송도 (인천대 메인 학생, 누락 시 보강): 화 13~15, 목 11~13
                    "20262001",
                    List.of(
                            new FreeSlotDto(2, 13),
                            new FreeSlotDto(2, 14),
                            new FreeSlotDto(4, 11),
                            new FreeSlotDto(4, 12)),
                    // 최연수 (인천대 판매자 A): 화 13~15, 수 14~16, 금 10~12 -> 정송도와 화 13~15 겹침
                    "20262002",
                    List.of(
                            new FreeSlotDto(2, 13),
                            new FreeSlotDto(2, 14),
                            new FreeSlotDto(3, 14),
                            new FreeSlotDto(3, 15),
                            new FreeSlotDto(5, 10),
                            new FreeSlotDto(5, 11)),
                    // 한지우 (인천대 판매자 B): 월 11~13, 목 11~13, 금 13~15 -> 정송도와 목 11~13 겹침
                    "20262003",
                    List.of(
                            new FreeSlotDto(1, 11),
                            new FreeSlotDto(1, 12),
                            new FreeSlotDto(4, 11),
                            new FreeSlotDto(4, 12),
                            new FreeSlotDto(5, 13),
                            new FreeSlotDto(5, 14)));

    private final JdbcTemplate db;
    private final FreeTimeDao freeTimes;
    private final TransactionTemplate transaction;

    public FreeTimeSeed(JdbcTemplate db, FreeTimeDao freeTimes, TransactionTemplate transaction) {
        this.db = db;
        this.freeTimes = freeTimes;
        this.transaction = transaction;
    }

    @EventListener(ApplicationReadyEvent.class)
    @Order(600)
    public void seedOnce() {
        seedGroup(MARKER, DEMO_SCHEDULES);
        seedGroup(INU_MARKER, INU_DEMO_SCHEDULES);
    }

    private void seedGroup(String marker, Map<String, List<FreeSlotDto>> schedules) {
        transaction.executeWithoutResult(
                status -> {
                    Integer done =
                            db.queryForObject(
                                    "SELECT COUNT(*) FROM catalog_meta WHERE name=?",
                                    Integer.class,
                                    marker);
                    if (done != null && done > 0) {
                        return;
                    }
                    int seededMembers = 0;
                    for (var entry : schedules.entrySet()) {
                        List<Long> memberIds =
                                db.queryForList(
                                        "SELECT id FROM member WHERE role='STUDENT' AND withdrawn=FALSE AND login_id=?",
                                        Long.class,
                                        entry.getKey());
                        for (Long memberId : memberIds) {
                            if (freeTimes.findByMember(memberId).isEmpty()) {
                                for (FreeSlotDto slot : entry.getValue()) {
                                    freeTimes.insertSlot(
                                            memberId, slot.getDayOfWeek(), slot.getHourSlot());
                                }
                                seededMembers++;
                            }
                        }
                    }
                    if (seededMembers > 0) {
                        db.update("INSERT INTO catalog_meta (name) VALUES (?)", marker);
                        log.info("시연 학생 {}명의 초기 공강 시간표를 투입했습니다 (marker={}).", seededMembers, marker);
                    }
                });
    }
}
