package com.campus.remarket.portal;

import com.campus.remarket.portal.dto.ShopChangeDto;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 가게 변경 이력 MyBatis 저장소. ShopChangeMapper.xml로 수정 전후의 운영 정보와 변경자를 기록·조회한다.
 */
@Mapper
public interface ShopChangeDao {
    int insert(ShopChangeDto dto);

    List<ShopChangeDto> forOwner(@Param("ownerId") Long ownerId);
    int deleteByShop(@Param("shopId") Long shopId);
}
