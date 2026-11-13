package com.campus.remarket.config;

import com.campus.remarket.notification.NotificationSchemaDao;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * 과거 주문 단위 알림의 유일 키를 수신자별 키로 보정한다. SQL과 DB별 DDL은 Mapper에서 관리한다.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class NotificationRecipientMigration implements ApplicationRunner {
    private final NotificationSchemaDao dao;

    public NotificationRecipientMigration(NotificationSchemaDao dao) {
        this.dao = dao;
    }

    @Override
    public void run(ApplicationArguments args) {
        migrate();
    }

    public void migrate() {
        String schema = dao.schema();
        var old = dao.orderConstraints(schema);
        if (old.isEmpty()) return;
        if (dao.recipientConstraints(schema).isEmpty()) dao.addRecipientConstraint();
        for (String name : old) {
            if (!name.matches("[A-Za-z0-9_]+"))
                throw new IllegalStateException("Unexpected notification constraint name");
            dao.dropOrderConstraint(name);
        }
    }
}