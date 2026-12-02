package com.campus.remarket.shop.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 가게 리뷰 AI 분석·요약 API 응답 DTO.
 */
@Data
public class ShopReviewSummaryDto {
    private Long shopId;
    private int reviewCount;
    private BigDecimal averageRating;
    private int positiveRatio;
    private String summary;
    private List<String> pros;
    private List<String> cons;
    private List<String> recommendedMenus;
    private String provider;
    private String modelName;
    private boolean aiPowered;
    private LocalDateTime analyzedAt;
}
