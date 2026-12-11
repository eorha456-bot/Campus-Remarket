package com.campus.remarket.member.dao;

import com.campus.remarket.member.model.Member;
import com.campus.remarket.member.model.Role;

import java.util.List;
import java.util.Optional;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 회원 MyBatis 저장소. 조회는 학교를 함께 읽고, 변경은 save를 호출한 시점에 SQL로 저장한다.
 */
@Mapper
public interface MemberDao {
    Optional<Member> findById(@Param("id") Long id);

    Long lockId(@Param("id") Long id);

    Optional<Member> findByAccountKey(@Param("accountKey") String accountKey);

    Optional<Member> findByEmail(@Param("email") String email);

    boolean existsByAccountKey(@Param("accountKey") String accountKey);

    boolean existsByEmail(@Param("email") String email);

    boolean existsByBusinessNo(@Param("businessNo") String businessNo);

    boolean existsByRole(@Param("role") Role role);

    List<Member> findByOwnerIdOrderByIdAsc(@Param("ownerId") Long ownerId);

    long countByOwnerId(@Param("ownerId") Long ownerId);

    List<Member> findAllByOrderByIdDesc();

    List<Member> findAllExcludingRoleOrderByIdDesc(@Param("excludedRole") Role excludedRole);

    int insert(Member member);

    int update(Member member);

    int delete(Member member);

    /**
     * 신규 회원은 생성 키를 객체에 반영한다. 기존 회원은 명시적인 UPDATE를 실행한다.
     */
    default Member save(Member member) {
        if (member.getId() == null) insert(member);
        else if (update(member) != 1) throw new IllegalStateException("회원이 존재하지 않습니다.");
        return member;
    }
}
