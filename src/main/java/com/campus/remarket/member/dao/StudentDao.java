package com.campus.remarket.member.dao;

import com.campus.remarket.member.dto.StudentDto;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 기존 학생 테이블 SQL의 MyBatis 계약. StudentMapper.xml로 회원 연결과 매너 온도 등 학생 데이터를 조회·저장한다.
 *
 * <p>메서드 이름은 XML의 SQL id와 일치해야 한다. 변경 건수 0은 대상 누락 또는 상태·버전 충돌을 뜻한다.
 */
@Mapper
public interface StudentDao {
    StudentDto selectOne(@Param("unisno") String unisno);

    StudentDto forMember(@Param("memberId") Long memberId);

    StudentDto lockOne(@Param("unisno") String unisno);

    int insert(StudentDto dto);

    int updateTemp(@Param("unisno") String unisno, @Param("temp") int temp);
}
