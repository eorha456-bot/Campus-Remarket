package com.campus.remarket.shop.dto;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 가게 리뷰 조회·저장 데이터. 학생이 남긴 별점(1~5), 선택 태그, 본문을 전달한다.
 */
@Data
public class ShopReviewDto {
    private Long reviewId;
    private Long shopId;
    private Long memberId;
    private String authorName;
    private String schoolName;
    private Integer rating;
    private String tagsCsv;
    private List<String> tags;
    private String content;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private boolean mine;
}
