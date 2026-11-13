package com.campus.remarket.board.controller;


import com.campus.remarket.auth.MarketMember;
import com.campus.remarket.board.dto.BoardCommentDto;
import com.campus.remarket.board.dto.BoardDto;
import com.campus.remarket.portal.StaffAccess;
import com.campus.remarket.board.service.BoardService;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 학교 게시판 JSON API. 로그인한 학생으로 작성자·학교를 결정하고 본인 글·댓글의 변경 권한을 검사한다.
 *
 * <p>HTTP 요청을 해석하는 경계이며, 응답 형식과 세션·권한 검증을 확인하는 곳이다.
 */
@RestController
@RequestMapping("/api/boards")
public class BoardApiController {
    private final MarketMember member;
    private final BoardService service;
    private final StaffAccess access;

    public BoardApiController(MarketMember member, BoardService service, StaffAccess access) {
        this.member = member;
        this.service = service;
        this.access = access;
    }

    @GetMapping
    public List<BoardDto> selectAll(@RequestParam(required = false) Integer categoryId) {
        return service.selectAll(categoryId);
    }

    @GetMapping("/session")
    public Map<String, String> session() {
        member.key();
        return Map.of("csrfToken", access.csrf());
    }

    @GetMapping("/{id}")
    public BoardDto selectOne(@PathVariable Long id) {
        return service.selectOne(id);
    }

    @PostMapping
    public BoardDto insert(
            @RequestBody BoardDto dto,
            @RequestHeader(value = "X-CSRF-Token", required = false) String csrf) {
        dto.setWriter(member.key());
        access.verify(csrf);
        service.insert(dto);
        return service.selectOne(dto.getPostId());
    }

    @PutMapping("/{id}")
    public BoardDto update(
            @PathVariable Long id,
            @RequestBody BoardDto dto,
            @RequestHeader(value = "X-CSRF-Token", required = false) String csrf) {
        member.board(id);
        access.verify(csrf);

        dto.setPostId(id);
        dto.setWriter(member.key());
        service.update(dto);
        return service.selectOne(id);
    }

    @DeleteMapping("/{id}")
    public void delete(
            @PathVariable Long id,
            @RequestHeader(value = "X-CSRF-Token", required = false) String csrf) {
        member.board(id);
        access.verify(csrf);
        service.delete(id);
    }

    public record CommentInput(String content) {
    }

    @GetMapping("/{id}/comments")
    public List<BoardCommentDto> comments(@PathVariable Long id) {
        return service.comments(id);
    }

    @PostMapping("/{id}/comments")
    public BoardCommentDto addComment(
            @PathVariable Long id,
            @RequestBody CommentInput input,
            @RequestHeader(value = "X-CSRF-Token", required = false) String csrf) {
        member.key();
        access.verify(csrf);
        var me = member.current();

        var dto = new BoardCommentDto();
        dto.setPostId(id);
        dto.setMemberId(me.getId());
        dto.setAuthorName(me.getName());
        dto.setSchoolName(me.getSchool() == null ? "캠퍼스 이웃" : me.getSchool().getName());
        dto.setContent(input.content());
        return service.addComment(dto);
    }

    @DeleteMapping("/{id}/comments/{commentId}")
    public void deleteComment(
            @PathVariable Long id,
            @PathVariable Long commentId,
            @RequestHeader(value = "X-CSRF-Token", required = false) String csrf) {
        member.key();
        access.verify(csrf);
        service.deleteComment(id, commentId, member.current().getId());
    }
}
