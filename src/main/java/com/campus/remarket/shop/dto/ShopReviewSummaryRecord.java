package com.campus.remarket.shop.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * shop_review_summaries 테이블의 캐시 행 데이터.
 */
@Data
public class ShopReviewSummaryRecord {
    private Long shopId;
    private int reviewCount;
    private BigDecimal averageRating;
    private int positiveRatio;
    private String summaryText;
    private String prosJson;
    private String consJson;
    private String menusJson;
    private String provider;
    private String modelName;
    private boolean stale;
    private LocalDateTime analyzedAt;
}
