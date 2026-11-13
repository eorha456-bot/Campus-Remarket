package com.campus.remarket.review.dao;

import com.campus.remarket.review.dto.MannerRatingDto;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 매너 평가 SQL의 MyBatis 계약. MannerRatingMapper.xml로 평가 저장·중복 확인·온도 집계를 수행한다.
 *
 * <p>메서드 이름은 XML의 SQL id와 일치해야 한다. 변경 건수 0은 대상 누락 또는 상태·버전 충돌을 뜻한다.
 */
@Mapper
public interface MannerRatingDao {
    MannerRatingDto selectOne(@Param("orderId") String orderId, @Param("reviewer") String reviewer);

    int insert(MannerRatingDto dto);
}
