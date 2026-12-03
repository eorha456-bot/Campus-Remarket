package com.campus.remarket.freetime.dao;

import com.campus.remarket.freetime.dto.FreeSlotDto;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 학생 공강 시간표 조회·저장 및 같은 학교 상품 공강 매칭 SQL 계약.
 */
@Mapper
public interface FreeTimeDao {
    List<FreeSlotDto> findByMember(@Param("memberId") Long memberId);

    int deleteByMember(@Param("memberId") Long memberId);

    int insertSlot(
            @Param("memberId") Long memberId,
            @Param("dayOfWeek") int dayOfWeek,
            @Param("hourSlot") int hourSlot);

    List<Long> findMatchingSaleIds(
            @Param("buyerMemberId") Long buyerMemberId, @Param("schoolId") Long schoolId);
}
