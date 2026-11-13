package com.campus.remarket.shop.dao;

import com.campus.remarket.shop.service.BusinessCategoryService.Category;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 업종 목록·행 잠금·버전 갱신·가게 업종명 동기화 SQL 계약.
 */
@Mapper
public interface BusinessCategoryDao {
    List<Category> list();

    Long lockByName(@Param("name") String name);

    Category lockById(@Param("id") long id);

    int insert(@Param("name") String name);

    int update(@Param("id") long id, @Param("name") String name);

    int renameShops(@Param("name") String name, @Param("previous") String previous);

    long countShops(@Param("name") String name);

    int delete(@Param("id") long id);
}
