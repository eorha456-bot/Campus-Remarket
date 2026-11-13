package com.campus.remarket.portal;

import com.campus.remarket.review.dto.MannerRatingDto;
import com.campus.remarket.shop.dto.ShopDto;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 운영 센터용 가게·거래·평가 MyBatis 조회와 갱신 계약. PortalShopMapper.xml에서 소유자별 조회와 가게 잠금을 수행한다.
 */
@Mapper
public interface PortalShopDao {
    ShopDto forOwner(@Param("ownerId") Long ownerId);

    ShopDto lock(@Param("id") Long id);

    int create(ShopDto shop);

    int updateInfo(ShopDto shop);

    int updateOperations(ShopDto shop);

    int updateStatus(ShopDto shop);

    int approval(@Param("id") Long id, @Param("approved") boolean approved);

    int assign(
            @Param("id") Long id,
            @Param("ownerId") Long ownerId,
            @Param("name") String name,
            @Param("businessNo") String businessNo);

    int location(
            @Param("id") Long id,
            @Param("lat") java.math.BigDecimal lat,
            @Param("lng") java.math.BigDecimal lng,
            @Param("address") String address);

    List<MannerRatingDto> ratings();

    List<com.campus.remarket.review.dto.TradeReviewDto> reviews();
}
