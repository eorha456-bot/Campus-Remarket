package com.campus.remarket.shop.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 가게 목록 카드에 표시할 리뷰 건수·평균 별점 집계 DTO.
 */
@Data
public class ShopRatingStatDto {
    private Long shopId;
    private int reviewCount;
    private BigDecimal averageRating;
}
