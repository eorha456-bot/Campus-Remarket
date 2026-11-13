package com.campus.remarket.board.dto;

/**
 * 게시판 분류 데이터. DB에 저장한 분류 식별자·이름을 화면 선택지와 게시글에 연결한다.
 *
 * <p>전달 객체의 값은 권한 증명이 아니다. 쓰기 요청의 작성자와 소속은 서버에서 다시 결정한다.
 */
public record BoardCategory(Integer id, String name) {
}
