package com.campus.remarket.notification;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 알림 수신자별 유일 키 보정을 위한 메타데이터·DDL Mapper. 이름은 서비스에서 검증한다.
 */
@Mapper
public interface NotificationSchemaDao {
    String schema();

    List<String> orderConstraints(@Param("schema") String schema);

    List<String> recipientConstraints(@Param("schema") String schema);

    void addRecipientConstraint();

    void dropOrderConstraint(@Param("name") String name);
}
