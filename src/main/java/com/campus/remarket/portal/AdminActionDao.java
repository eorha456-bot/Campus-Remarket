package com.campus.remarket.portal;

import com.campus.remarket.portal.dto.AdminActionDto;

import org.apache.ibatis.annotations.Mapper;

import java.util.List;

/**
 * 관리자 작업 이력 MyBatis 저장소. AdminActionMapper.xml로 승인·배정 작업과 메모를 저장·조회한다.
 */
@Mapper
public interface AdminActionDao {
    int insert(AdminActionDto action);

    List<AdminActionDto> recent();

    AdminActionDto latestPublication(Long shopId);
    int deleteByShop(@org.apache.ibatis.annotations.Param("shopId") Long shopId);
}
