package com.campus.remarket.member.dao;

import com.campus.remarket.member.model.School;

import java.util.List;
import java.util.Optional;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.springframework.dao.OptimisticLockingFailureException;

/**
 * 학교 MyBatis 저장소. version 조건부 UPDATE로 다른 요청의 변경을 덮어쓰지 않는다.
 */
@Mapper
public interface SchoolDao {
    Optional<School> findById(@Param("id") Long id);

    Optional<School> lockById(@Param("id") Long id);

    List<School> findAllByOrderByNameAsc();

    boolean existsByName(@Param("name") String name);

    Optional<School> findByName(@Param("name") String name);

    Optional<School> findByCampusCode(@Param("code") String code);

    List<School> findByCampusCodeIsNotNullOrderByNameAsc();

    int insert(School school);

    int update(School school);

    int delete(School school);

    record MemberCount(Long schoolId, long count) {
    }

    long countMembers(@Param("id") Long id);

    List<MemberCount> memberCounts();

    long countUsages(@Param("id") Long id);

    int updateBoardSchoolName(School school);

    int updateBoardCommentSchoolName(School school);

    int updateShopReviewSchoolName(School school);

    default School save(School school) {
        if (school.getId() == null) insert(school);
        else {
            if (update(school) != 1) throw new OptimisticLockingFailureException("학교 정보가 변경되었습니다. 새로고침하세요.");
            school.advanceVersion();
        }
        return school;
    }
}
