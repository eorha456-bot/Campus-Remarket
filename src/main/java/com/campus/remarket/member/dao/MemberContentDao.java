package com.campus.remarket.member.dao;

import com.campus.remarket.member.service.MemberProfileService.Review;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 회원 표시 이름 동기화·탈퇴 후 알림 정리·프로필 집계 SQL. 회원 변경 트랜잭션에 참여한다.
 */
@Mapper
public interface MemberContentDao {
    int updatePostAuthor(@Param("name") String name, @Param("memberId") long memberId);

    int updateCommentAuthor(@Param("name") String name, @Param("memberId") long memberId);

    int updateShopReviewAuthor(@Param("name") String name, @Param("memberId") long memberId);

    int disableContacts(@Param("memberId") long memberId);

    int disableDeliveries(@Param("memberId") long memberId);

    long completedSales(@Param("key") String key);

    List<Review> allReviews(@Param("key") String key);
}
