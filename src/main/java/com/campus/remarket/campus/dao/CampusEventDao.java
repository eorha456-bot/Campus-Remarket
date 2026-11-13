package com.campus.remarket.campus.dao;

import com.campus.remarket.campus.dto.StudentEvent;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 학교별 행사 조회·등록 SQL. 학교와 작성자 ID는 검증된 서버 값만 받는다.
 */
@Mapper
public interface CampusEventDao {
    List<StudentEvent> list(@Param("schoolId") long schoolId);

    int insert(@Param("schoolId") long schoolId, @Param("authorId") long authorId, @Param("event") StudentEvent event);
}
