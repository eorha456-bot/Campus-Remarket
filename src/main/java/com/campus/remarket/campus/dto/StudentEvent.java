package com.campus.remarket.campus.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.LocalDate;

/**
 * 학교 행사 입출력 데이터. 작성자와 학교는 로그인 세션에서 결정하고, 날짜·종류·장소를 전달한다.
 *
 * <p>전달 객체의 값은 권한 증명이 아니다. 쓰기 요청의 작성자와 소속은 서버에서 다시 결정한다.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record StudentEvent(
        String title,
        @JsonFormat(shape = JsonFormat.Shape.STRING) LocalDate start,
        String category,
        String location,
        String audience) {
}
