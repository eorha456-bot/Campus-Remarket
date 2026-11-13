package com.campus.remarket.member.service;

import com.campus.remarket.market.service.SalesService;

import com.campus.remarket.auth.MarketMember;
import com.campus.remarket.member.dao.StudentDao;
import com.campus.remarket.market.dto.SalesDto;

import com.campus.remarket.member.model.Member;
import com.campus.remarket.member.dao.MemberDao;

import org.springframework.http.HttpStatus;
import com.campus.remarket.member.dao.MemberContentDao;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.*;

/**
 * 학생 프로필·가입 정보·수정 상태를 조회하고 변경한다. 회원 엔티티와 학생 연결 정보를 함께 관리한다.
 *
 * <p>업무 규칙을 변경할 때의 진입점이다. @Transactional 메서드는 DB 변경을 하나의 작업으로 묶는다.
 */
@Service
@Transactional(readOnly = true)
public class MemberProfileService {
    public record Review(
            Integer score,
            String feedback,
            String sentiment,
            int delta,
            String attitude,
            String content,
            LocalDateTime createdAt) {
    }

    public record FeedbackCount(String label, long count) {
    }

    public record Summary(
            int total,
            long good,
            long bad,
            long neutral,
            long stars,
            Double averageScore,
            long completedTrades,
            Double satisfactionRate,
            List<FeedbackCount> feedback) {
    }

    public record Listing(
            Long selno,
            String category,
            String name,
            Integer currentPrice,
            String status,
            String location,
            Long sellerMemberId,
            String sellerName,
            String sellerSchoolName,
            java.math.BigDecimal sellerTemperature) {
    }

    public record Profile(
            Long memberId,
            String name,
            String schoolName,
            String role,
            Double temperature,
            boolean verifiedMember,
            boolean own,
            Summary summary,
            List<Review> reviews,
            List<Listing> listings) {
    }

    private final MarketMember actor;
    private final MemberDao members;
    private final StudentDao students;
    private final SalesService sales;
    private final MemberContentDao content;

    public MemberProfileService(
            MarketMember actor,
            MemberDao members,
            StudentDao students,
            SalesService sales,
            MemberContentDao content) {
        this.actor = actor;
        this.members = members;
        this.students = students;
        this.sales = sales;
        this.content = content;
    }

    public Profile me() {
        actor.key();
        return profile(actor.current(), null);
    }

    public Profile seller(Long saleId) {
        var sale = sales.selectOne(saleId);
        var member =
                sale.getSellerMemberId() == null
                        ? null
                        : members.findById(sale.getSellerMemberId()).orElse(null);
        return profile(member, sale);
    }

    private Profile profile(Member member, SalesDto origin) {
        var current = actor.current();
        boolean own = member != null && current != null && member.getId().equals(current.getId());
        var student =
                member == null
                        ? students.selectOne(origin.getSeller())
                        : students.forMember(member.getId());
        if (member != null && member.isStudent() && student == null)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "학생 회원 연결을 확인해 주세요.");
        String key = student == null ? null : student.getUnisno();
        List<Review> received = key == null ? List.of() : reviews(key);
        var starScores =
                received.stream()
                        .filter(r -> r.score() != null)
                        .mapToInt(Review::score)
                        .summaryStatistics();
        long good = received.stream().filter(r -> r.sentiment().equals("GOOD")).count();
        long completed =
                key == null
                        ? 0
                        : content.completedSales(key);
        var feedback = new ArrayList<FeedbackCount>();
        for (var item :
                List.of(
                        Map.entry("시간엄수", "시간 약속을 잘 지켜요."),
                        Map.entry("친절매너", "친절하고 배려가 넘쳐요."),
                        Map.entry("빠른응답", "답변이 빨라요."),
                        Map.entry("상품상태좋음", "상품 상태가 좋아요."))) {
            long count =
                    received.stream()
                            .filter(
                                    r ->
                                            r.sentiment().equals("GOOD")
                                                    && r.attitude() != null
                                                    && Arrays.stream(r.attitude().split("[,·\\n]"))
                                                    .anyMatch(
                                                            tag ->
                                                                    tag.replace(" ", "")
                                                                            .equals(
                                                                                    item
                                                                                            .getKey())))
                            .count();
            if (count > 0) feedback.add(new FeedbackCount(item.getValue(), count));
        }
        feedback.sort(Comparator.comparingLong(FeedbackCount::count).reversed());
        var summary =
                new Summary(
                        received.size(),
                        good,
                        received.stream().filter(r -> r.sentiment().equals("BAD")).count(),
                        received.stream().filter(r -> r.sentiment().equals("NEUTRAL")).count(),
                        starScores.getCount(),
                        starScores.getCount() == 0 ? null : starScores.getAverage(),
                        completed,
                        received.isEmpty() ? null : good * 100.0 / received.size(),
                        feedback);
        var listings =
                sales.selectAll().stream()
                        .filter(
                                s ->
                                        member == null
                                                ? s.getSellerMemberId() == null
                                                && origin.getSeller().equals(s.getSeller())
                                                : member.getId().equals(s.getSellerMemberId()))
                        .map(
                                s ->
                                        new Listing(
                                                s.getSelno(),
                                                s.getCategory(),
                                                s.getName(),
                                                s.getCurrentPrice(),
                                                s.getStatus(),
                                                s.getLocation(),
                                                s.getSellerMemberId(),
                                                s.getSellerName(),
                                                s.getSellerSchoolName(),
                                                s.getSellerTemperature()))
                        .toList();
        Double temperature = student == null ? null : student.getTemp() / 10.0;
        return new Profile(
                member == null ? null : member.getId(),
                member == null ? "기존 시연 판매자" : member.getName(),
                member == null || member.getSchool() == null ? null : member.getSchool().getName(),
                member == null ? "STUDENT" : member.getRole().name(),
                temperature,
                member != null,
                own,
                summary,
                own ? received : List.of(),
                listings);
    }

    private List<Review> reviews(String key) {
        var reviews = new ArrayList<Review>();
        reviews.addAll(content.scoreReviews(key));
        reviews.addAll(content.mannerReviews(key));
        reviews.sort(
                Comparator.comparing(
                        Review::createdAt, Comparator.nullsLast(Comparator.reverseOrder())));
        return reviews;
    }
}
