package com.campus.remarket.config;

import com.campus.remarket.engagement.service.EngagementService;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * 이전 북마크 데이터를 좋아요로 통합하는 시작 시 작업. 중복 반응을 피하면서 기존 사용자의 내 목록을 유지한다.
 */
@Component
public class LikeMigration implements ApplicationRunner {
    private final EngagementService engagement;

    public LikeMigration(EngagementService engagement) {
        this.engagement = engagement;
    }

    public void run(ApplicationArguments args) {
        engagement.consolidateBookmarks();
    }
}
