package com.campus.remarket.board.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 게시글 댓글 데이터. 부모 글 번호와 작성자·본문·작성 시각을 전달한다.
 *
 * <p>전달 객체의 값은 권한 증명이 아니다. 쓰기 요청의 작성자와 소속은 서버에서 다시 결정한다.
 */
@Data
public class BoardCommentDto {
    private Long commentId;
    private Long postId;
    private Long memberId;
    private String authorName;
    private String schoolName;
    private String content;
    private LocalDateTime regtime;
}
