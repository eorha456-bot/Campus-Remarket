package com.campus.remarket.shop.dao;

import com.campus.remarket.shop.dto.ShopDto;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 가게 SQL의 MyBatis 계약. ShopMapper.xml로 가게 목록·상세·저장과 관련 조회를 수행한다.
 *
 * <p>메서드 이름은 XML의 SQL id와 일치해야 한다. 변경 건수 0은 대상 누락 또는 상태·버전 충돌을 뜻한다.
 */
@Mapper
public interface ShopDao {
    List<ShopDto> selectAll();
    List<ShopDto> selectBySchool(@Param("schoolId") Long schoolId);

    ShopDto selectOne(@Param("id") Long id);

    int insert(ShopDto dto);

    int update(ShopDto dto);

    int delete(@Param("id") Long id);
}
