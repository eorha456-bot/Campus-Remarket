package com.campus.remarket.shop.dao;

import com.campus.remarket.shop.dto.ShopRatingStatDto;
import com.campus.remarket.shop.dto.ShopReviewDto;
import com.campus.remarket.shop.dto.ShopReviewSummaryRecord;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 가게 리뷰 및 AI 요약 캐시 SQL의 MyBatis 계약. ShopReviewMapper.xml이 구현한다.
 */
@Mapper
public interface ShopReviewDao {
    List<ShopReviewDto> selectByShop(@Param("shopId") Long shopId);

    ShopReviewDto selectOne(@Param("reviewId") Long reviewId);

    ShopReviewDto selectByShopAndMember(@Param("shopId") Long shopId, @Param("memberId") Long memberId);

    int insert(ShopReviewDto dto);

    int update(ShopReviewDto dto);

    int delete(@Param("reviewId") Long reviewId);

    int deleteByShop(@Param("shopId") Long shopId);

    List<ShopRatingStatDto> selectRatingStatsBySchool(@Param("schoolId") Long schoolId);

    List<ShopRatingStatDto> selectAllRatingStats();

    ShopReviewSummaryRecord selectSummary(@Param("shopId") Long shopId);

    int insertSummary(ShopReviewSummaryRecord record);

    int updateSummary(ShopReviewSummaryRecord record);

    int markSummaryStale(@Param("shopId") Long shopId);

    int deleteSummary(@Param("shopId") Long shopId);
}
