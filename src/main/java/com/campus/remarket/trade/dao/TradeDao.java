package com.campus.remarket.trade.dao;

import com.campus.remarket.trade.dto.TradeDto;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 직거래 주문 SQL의 MyBatis 계약. TradeMapper.xml의 조건부 UPDATE 결과 건수로 허용된 상태 전이인지 판별한다.
 *
 * <p>메서드 이름은 XML의 SQL id와 일치해야 한다. 변경 건수 0은 대상 누락 또는 상태·버전 충돌을 뜻한다.
 */
@Mapper
public interface TradeDao {
    List<TradeDto> selectAll();
    List<TradeDto> selectBySchool(@Param("schoolId") Long schoolId);

    TradeDto selectOne(@Param("id") String id);

    TradeDto lockOne(@Param("id") String id);

    int insert(TradeDto dto);

    int complete(@Param("id") String id);

    int meeting(TradeDto dto);

    int cancel(@Param("id") String id);
}
