package com.campus.remarket.board.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 게시글 데이터. 작성자·학교·분류·본문과 조회 시 계산한 댓글 수를 포함한다.
 *
 * <p>전달 객체의 값은 권한 증명이 아니다. 쓰기 요청의 작성자와 소속은 서버에서 다시 결정한다.
 */
@Data
public class BoardDto {
    private Long schoolId;
    private Long postId;
    private Integer categoryId;
    private String categoryName;
    private String writer;
    private Long authorMemberId;
    private String authorName;
    private String schoolName;
    private int commentCount;
    private String title;
    private String content;
    private LocalDateTime regtime;
}
