package com.campus.remarket.config;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * 기존 DB를 유지하면서 신규 컬럼(member.credentials_version)과 길이 보정(trade_reviews.order_id VARCHAR(64))을
 * 애플리케이션 시작 시 멱등적으로 적용한다.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class SchemaIntegrityMigration implements ApplicationRunner {
    private final SchemaIntegrityDao dao;

    public SchemaIntegrityMigration(SchemaIntegrityDao dao) {
        this.dao = dao;
    }

    @Override
    public void run(ApplicationArguments args) {
        migrate();
    }

    public void migrate() {
        String schema = dao.schema();
        if (dao.hasColumn(schema, "member", "credentials_version") == 0) {
            dao.addMemberCredentialsVersion();
        }
        if (dao.hasTable(schema, "sales") > 0
                && dao.hasColumn(schema, "sales", "freetime_booking_enabled") == 0) {
            dao.addSalesFreetimeBookingEnabled();
        }
        Integer orderIdLength = dao.columnMaxLength(schema, "trade_reviews", "order_id");
        if (orderIdLength != null && orderIdLength < 64) {
            dao.widenTradeReviewOrderId();
        }
    }
}
