package com.campus.remarket.board.dao;

import com.campus.remarket.board.dto.BoardCategory;
import com.campus.remarket.board.dto.BoardCommentDto;
import com.campus.remarket.board.dto.BoardDto;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 게시글과 댓글 SQL의 MyBatis 계약. BoardMapper.xml의 분류 조인·목록·상세·등록·수정·삭제와 연결된다.
 *
 * <p>메서드 이름은 XML의 SQL id와 일치해야 한다. 변경 건수 0은 대상 누락 또는 상태·버전 충돌을 뜻한다.
 */
@Mapper
public interface BoardDao {
    List<BoardDto> selectAll(
            @Param("schoolId") Long schoolId, @Param("categoryId") Integer categoryId);

    BoardDto selectOne(@Param("id") Long id);

    int insert(BoardDto post);

    int update(BoardDto post);

    int delete(@Param("id") Long id);

    List<BoardCategory> categories();

    boolean categoryExists(@Param("id") Integer id);

    List<BoardCommentDto> comments(@Param("postId") Long postId);

    BoardCommentDto comment(@Param("id") Long id);

    int insertComment(BoardCommentDto comment);

    int deleteComment(@Param("id") Long id, @Param("memberId") Long memberId);
}
