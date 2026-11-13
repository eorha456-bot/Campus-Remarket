package com.campus.remarket.review.dao;

import com.campus.remarket.review.dto.TradeReviewDto;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 거래 후기 SQL의 MyBatis 계약. TradeReviewMapper.xml로 후기 저장과 대상별 조회를 수행한다.
 *
 * <p>메서드 이름은 XML의 SQL id와 일치해야 한다. 변경 건수 0은 대상 누락 또는 상태·버전 충돌을 뜻한다.
 */
@Mapper
public interface TradeReviewDao {
    int insert(TradeReviewDto dto);

    int countByOrderAndReviewer(
            @Param("orderId") String orderId, @Param("reviewerId") String reviewerId);

    Integer getStudentTemperature(@Param("userId") String userId);

    int updateStudentTemperature(@Param("userId") String userId, @Param("delta") int delta);

    List<TradeReviewDto> selectByTargetId(@Param("targetId") String targetId);
}
