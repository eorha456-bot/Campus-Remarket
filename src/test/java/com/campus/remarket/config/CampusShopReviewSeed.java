package com.campus.remarket.config;

import com.campus.remarket.member.dao.MemberDao;
import com.campus.remarket.member.dao.SchoolDao;
import com.campus.remarket.member.model.Member;
import com.campus.remarket.member.model.StudentStatus;
import com.campus.remarket.shop.dao.ShopDao;
import com.campus.remarket.shop.dao.ShopReviewDao;
import com.campus.remarket.shop.dto.ShopDto;
import com.campus.remarket.shop.dto.ShopReviewDto;

import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Profile;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 로컬 시연(local-demo) 전용 가게 리뷰 시드. 운영 JAR에는 포함되지 않는다.
 */
@Component
@Profile("local-demo")
public class CampusShopReviewSeed {
    private final ShopDao shops;
    private final ShopReviewDao reviews;
    private final MemberDao members;
    private final SchoolDao schools;
    private final PasswordEncoder passwords;

    public CampusShopReviewSeed(
            ShopDao shops,
            ShopReviewDao reviews,
            MemberDao members,
            SchoolDao schools,
            PasswordEncoder passwords) {
        this.shops = shops;
        this.reviews = reviews;
        this.members = members;
        this.schools = schools;
        this.passwords = passwords;
    }

    @EventListener(ApplicationReadyEvent.class)
    @Order(200)
    @Transactional
    public void ready() {
        var inhaOpt = schools.findByName("인하대학교");
        if (inhaOpt.isEmpty()) return;
        var inha = inhaOpt.get();

        Member s1 = ensureStudent("20261234", "테스트학생", "test@inha.edu", inha);
        Member s2 = ensureStudent("20261231", "인하대 학생 A", "demo-reviewer-a@inha.edu", inha);
        Member s3 = ensureStudent("20261232", "인하대 학생 B", "demo-reviewer-b@inha.edu", inha);

        seedShop(
                "이태리부대찌개 인하대역점",
                List.of(
                        new Sample(s2, 5, "가성비,양많음,재방문의사", "부대찌개 양이 정말 푸짐하고 라면사리랑 밥 리필이 돼서 학생 가성비 최고예요!"),
                        new Sample(s3, 4, "양많음,웨이팅있음", "부대전골 국물이 얼큰하고 맛있어요. 다만 점심 12시쯤 가면 웨이팅이 꽤 있어서 조금 일찍 가는 걸 추천합니다."),
                        new Sample(s1, 5, "가성비,친절함", "직원분들이 친절하고 회전율이 빨라서 공강 시간에 부대찌개 먹기 좋아요.")));

        seedShop(
                "고수찜닭 본점",
                List.of(
                        new Sample(s2, 5, "양많음,재방문의사", "찜닭 순살에 당면 추가해서 먹으면 둘이서 배불리 먹어요. 단짠 양념이 중독적입니다."),
                        new Sample(s3, 4, "청결함,친절함", "매장이 깔끔하고 찜닭이 맛있어요. 저녁 피크 시간에는 조금 붐비고 대기할 수 있어요.")));

        seedShop(
                "양궈푸마라탕 인하대점",
                List.of(
                        new Sample(s2, 5, "혼밥추천,청결함", "재료가 신선하고 매장도 깨끗해서 혼밥하기 좋아요. 마라탕 1단계가 딱 알맞고 담백합니다."),
                        new Sample(s3, 4, "가성비,웨이팅있음", "마라샹궈도 맛있고 재료 종류가 다양해요. 점심시간에는 줄 서서 기다려야 할 때가 있습니다.")));
    }

    private record Sample(Member author, int rating, String tagsCsv, String content) {}

    private void seedShop(String shopName, List<Sample> samples) {
        ShopDto shop =
                shops.selectAll().stream()
                        .filter(s -> shopName.equals(s.getShopname()))
                        .findFirst()
                        .orElse(null);
        if (shop == null) return;
        if (!reviews.selectByShop(shop.getShopId()).isEmpty()) return;

        for (Sample sample : samples) {
            if (reviews.selectByShopAndMember(shop.getShopId(), sample.author().getId()) != null) {
                continue;
            }
            ShopReviewDto dto = new ShopReviewDto();
            dto.setShopId(shop.getShopId());
            dto.setMemberId(sample.author().getId());
            dto.setAuthorName(sample.author().getName());
            dto.setSchoolName("인하대학교");
            dto.setRating(sample.rating());
            dto.setTagsCsv(sample.tagsCsv());
            dto.setContent(sample.content());
            reviews.insert(dto);
        }
    }

    private Member ensureStudent(
            String loginId,
            String name,
            String email,
            com.campus.remarket.member.model.School school) {
        String accountKey = Member.accountKey(school.getId(), loginId);
        return members.findByAccountKey(accountKey)
                .orElseGet(
                        () ->
                                members.save(
                                        Member.student(
                                                loginId,
                                                passwords.encode("campus1234!"),
                                                name,
                                                email,
                                                "010-0000-0000",
                                                StudentStatus.ENROLLED,
                                                school)));
    }
}
