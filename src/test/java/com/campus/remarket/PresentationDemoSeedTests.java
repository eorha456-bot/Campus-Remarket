package com.campus.remarket;

import com.campus.remarket.config.PresentationDemoSeed;
import com.campus.remarket.member.dao.MemberDao;
import com.campus.remarket.member.model.Member;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.net.CookieManager;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "spring.datasource.url=jdbc:h2:mem:presentationseed;MODE=MySQL;DB_CLOSE_DELAY=-1",
                "campus.notifications.initial-delay-ms=3600000",
                "campus.seed-example-members=false",
                "campus.shops.seed-selected=false",
                "campus.demo-campus.enabled=false",
                "campus.presentation-seed.enabled=true",
                "campus.ai.provider=fallback"
        })
class PresentationDemoSeedTests {
    @LocalServerPort int port;
    @Autowired PresentationDemoSeed seed;
    @Autowired JdbcTemplate db;
    @Autowired MemberDao members;

    final JsonMapper json = JsonMapper.builder().build();

    @Test
    void seedsPresentationDataOnceIdempotentlyAndServesAllEndpoints() throws Exception {
        Integer memberCountBefore = db.queryForObject("SELECT COUNT(*) FROM member", Integer.class);
        Integer salesCountBefore = db.queryForObject("SELECT COUNT(*) FROM sales", Integer.class);
        Integer shopsCountBefore = db.queryForObject("SELECT COUNT(*) FROM shops", Integer.class);
        Integer reviewCountBefore =
                db.queryForObject("SELECT COUNT(*) FROM shop_reviews", Integer.class);
        Integer eventCountBefore =
                db.queryForObject("SELECT COUNT(*) FROM student_campus_events", Integer.class);

        assertTrue(memberCountBefore >= 16, "인하대·인천대 시연 계정이 모두 시드되어야 합니다.");
        assertTrue(salesCountBefore >= 9, "인하대(4건)·인천대(5건) 중고거래 시드 상품이 생성되어야 합니다.");
        assertTrue(shopsCountBefore >= 8, "인하대·인천대 각 승인 3곳 + 미승인 1곳 가게가 생성되어야 합니다.");
        assertEquals(16, reviewCountBefore, "인하대 3곳(8건) + 인천대 3곳(8건) 총 16건의 샘플 리뷰가 생성되어야 합니다.");
        assertTrue(eventCountBefore >= 6, "인하대·인천대 학교 일정이 각각 생성되어야 합니다.");

        // 인하대·인천대 사장님 계정에 shopId가 연결되어 사장님 센터에서 바로 조회 가능해야 함
        Member ownerItaly =
                members.findByAccountKey(Member.accountKey(null, "owner_italy")).orElseThrow();
        assertNotNull(ownerItaly.getShopId());
        Member ownerAprok =
                members.findByAccountKey(Member.accountKey(null, "owner_inu_aprok")).orElseThrow();
        assertNotNull(ownerAprok.getShopId());

        // 2회차 호출은 멱등적으로 건너뛰며 데이터 중복이 없어야 함
        assertFalse(seed.seedOnce());
        assertEquals(memberCountBefore, db.queryForObject("SELECT COUNT(*) FROM member", Integer.class));
        assertEquals(salesCountBefore, db.queryForObject("SELECT COUNT(*) FROM sales", Integer.class));
        assertEquals(shopsCountBefore, db.queryForObject("SELECT COUNT(*) FROM shops", Integer.class));
        assertEquals(
                reviewCountBefore,
                db.queryForObject("SELECT COUNT(*) FROM shop_reviews", Integer.class));

        // 비로그인 공개 API로 인하대+인천대 승인 가게 6곳 및 상품·AI 요약 확인
        HttpClient guest = HttpClient.newBuilder().cookieHandler(new CookieManager()).build();
        JsonNode products = getJson(guest, "/api/products");
        assertTrue(products.size() >= 9);
        boolean hasDiscounted = false;
        for (JsonNode p : products) {
            if (p.get("discount").asInt() == 20) hasDiscounted = true;
        }
        assertTrue(hasDiscounted, "타임할인(20%) 적용 상품이 포함되어야 합니다.");

        JsonNode shops = getJson(guest, "/api/shops");
        assertEquals(4, shops.size(), "비로그인 기본 학교(인하대) 4색 상태 배지 승인 가게 4곳이 노출되어야 합니다.");
        Set<String> statuses = new HashSet<>();
        Long italyShopId = null;
        for (JsonNode s : shops) {
            statuses.add(s.get("status").asText());
            if ("이태리부대찌개 인하대역점".equals(s.get("title").asText())) {
                italyShopId = s.get("id").asLong();
            }
        }
        assertEquals(
                Set.of("영업중", "혼잡", "영업종료", "휴무"),
                statuses,
                "인하대 4개 가게가 영업중·혼잡·영업종료·휴무 4가지 상태 배지를 모두 표시해야 합니다.");
        assertNotNull(italyShopId, "이태리부대찌개 인하대역점이 목록에 있어야 합니다.");
        JsonNode reviewsPayload = getJson(guest, "/api/shops/" + italyShopId + "/reviews");
        assertTrue(reviewsPayload.get("reviews").size() >= 2);
        assertFalse(reviewsPayload.get("summary").get("summary").asText().isBlank());

        // 인천대학교 학생(20262001) 로그인 시 인천대 전용 상품·가게·공강 매칭·커뮤니티·일정이 모두 즉시 동작
        HttpClient inuStudent = loginStudent("인천대학교", "20262001");
        JsonNode inuProducts = getJson(inuStudent, "/api/products");
        assertEquals(5, inuProducts.size(), "인천대 상품 5건만 격리 노출되어야 합니다.");
        boolean inuHasDiscount = false;
        for (JsonNode p : inuProducts) {
            if (p.get("discount").asInt() == 20) inuHasDiscount = true;
        }
        assertTrue(inuHasDiscount, "인천대 타임할인(20%) 상품이 포함되어야 합니다.");

        JsonNode inuShops = getJson(inuStudent, "/api/shops");
        assertEquals(3, inuShops.size(), "인천대 승인 가게 3곳이 노출되어야 합니다.");
        long inuShopId = inuShops.get(0).get("id").asLong();
        JsonNode inuReviews = getJson(inuStudent, "/api/shops/" + inuShopId + "/reviews");
        assertTrue(inuReviews.get("reviews").size() >= 2);
        assertFalse(inuReviews.get("summary").get("summary").asText().isBlank());

        JsonNode inuMatches = getJson(inuStudent, "/api/freetime/matches/products");
        assertEquals(4, inuMatches.get("mySlotCount").asInt());
        assertEquals(4, inuMatches.get("matchingSaleIds").size(), "인천대 판매자 2명의 상품 4건이 공강 매칭되어야 합니다.");

        JsonNode inuBoards = getJson(inuStudent, "/api/boards");
        assertEquals(3, inuBoards.size(), "인천대 커뮤니티 글 3건이 노출되어야 합니다.");
    }

    private HttpClient loginStudent(String schoolName, String loginId) throws Exception {
        HttpClient client = HttpClient.newBuilder().cookieHandler(new CookieManager()).build();
        String schoolId = null;
        for (JsonNode s : getJson(client, "/api/members/schools")) {
            if (schoolName.equals(s.get("name").asText())) {
                schoolId = s.get("id").asText();
            }
        }
        assertNotNull(schoolId);
        String csrf = getJson(client, "/api/security/csrf").get("token").asText();
        var res =
                client.send(
                        HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/members/login"))
                                .header("Content-Type", "application/json")
                                .header("X-Account-CSRF", csrf)
                                .POST(
                                        HttpRequest.BodyPublishers.ofString(
                                                "{\"schoolId\":"
                                                        + schoolId
                                                        + ",\"loginId\":\""
                                                        + loginId
                                                        + "\",\"password\":\"campus1234!\"}"))
                                .build(),
                        HttpResponse.BodyHandlers.ofString());
        assertEquals(200, res.statusCode(), res.body());
        return client;
    }

    private JsonNode getJson(HttpClient client, String path) throws Exception {
        var res =
                client.send(
                        HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                                .GET()
                                .build(),
                        HttpResponse.BodyHandlers.ofString());
        assertEquals(200, res.statusCode(), res.body());
        return json.readTree(res.body());
    }
}
