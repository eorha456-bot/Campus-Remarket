package com.campus.remarket.trade.dao;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 구매자별 예약 요청 키와 최초 응답을 보관한다. 학생 행 잠금은 동일 키의 동시 요청을 직렬화한다.
 */
@Mapper
public interface ReservationDao {
    record Saved(String payload, String response) {
    }

    Long lockBuyer(@Param("memberId") long memberId);

    Saved find(@Param("memberId") long memberId, @Param("key") String key);

    int insert(@Param("memberId") long memberId, @Param("key") String key, @Param("payload") String payload, @Param("orderId") String orderId, @Param("response") String response);
}
