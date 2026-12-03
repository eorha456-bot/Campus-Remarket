package com.campus.remarket.config;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 기존 MySQL·H2 데이터베이스에 추가 컬럼과 길이 보정을 멱등적으로 적용하기 위한 메타데이터·DDL 매퍼.
 */
@Mapper
public interface SchemaIntegrityDao {
    String schema();

    long hasTable(@Param("schema") String schema, @Param("table") String table);

    long hasColumn(
            @Param("schema") String schema,
            @Param("table") String table,
            @Param("column") String column);

    Integer columnMaxLength(
            @Param("schema") String schema,
            @Param("table") String table,
            @Param("column") String column);

    void addMemberCredentialsVersion();

    void addSalesFreetimeBookingEnabled();

    void widenTradeReviewOrderId();
}
