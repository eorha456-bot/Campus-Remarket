package com.campus.remarket.engagement.dao;

import com.campus.remarket.engagement.service.EngagementService.State;
import com.campus.remarket.engagement.service.EngagementService.Target;

import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 좋아요 SQL. 학교 범위와 대상 목록은 XML의 바인딩·foreach로 처리하여 SQL 문자열 조합을 없앤다.
 */
@Mapper
public interface EngagementDao {
    record Item(String type, long id, String title, String subtitle, Integer price, String photo, long parentId,
                LocalDateTime savedAt) {
    }

    List<State> states(@Param("targets") List<Target> targets, @Param("memberId") Long memberId, @Param("schoolId") long schoolId, @Param("admin") boolean admin, @Param("guest") boolean guest);

    long visible(@Param("target") Target target, @Param("schoolId") long schoolId, @Param("admin") boolean admin);

    long reactions(@Param("memberId") long memberId, @Param("target") Target target);

    int insert(@Param("memberId") long memberId, @Param("target") Target target);

    int delete(@Param("memberId") long memberId, @Param("target") Target target);

    int deleteTarget(@Param("type") String type, @Param("id") long id);

    int deletePostCommentReactions(@Param("postId") long postId);

    int copyBookmarks();

    int deleteBookmarks();

    long countSaved(@Param("memberId") long memberId, @Param("type") String type, @Param("schoolId") long schoolId, @Param("admin") boolean admin);

    List<Item> saved(@Param("memberId") long memberId, @Param("type") String type, @Param("schoolId") long schoolId, @Param("admin") boolean admin, @Param("offset") int offset);
}
