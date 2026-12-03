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

        assertTrue(memberCountBefore >= 9, "관리자·학생·사장·매니저 계정이 시드되어야 합니다.");
        assertTrue(salesCountBefore >= 5, "중고거래 시드 상품이 생성되어야 합니다.");
        assertTrue(shopsCountBefore >= 4, "승인 3곳 + 미승인 1곳 가게가 생성되어야 합니다.");
        assertEquals(8, reviewCountBefore, "3개 가게에 총 8건의 샘플 리뷰가 생성되어야 합니다.");
        assertTrue(eventCountBefore >= 3, "학교 일정이 생성되어야 합니다.");

        // 사장님 계정에 shopId가 연결되어 사장님 센터에서 바로 조회 가능해야 함
        Member ownerItaly =
                members.findByAccountKey(Member.accountKey(null, "owner_italy")).orElseThrow();
        assertNotNull(ownerItaly.getShopId());

        // 2회차 호출은 멱등적으로 건너뛰며 데이터 중복이 없어야 함
        assertFalse(seed.seedOnce());
        assertEquals(memberCountBefore, db.queryForObject("SELECT COUNT(*) FROM member", Integer.class));
        assertEquals(salesCountBefore, db.queryForObject("SELECT COUNT(*) FROM sales", Integer.class));
        assertEquals(shopsCountBefore, db.queryForObject("SELECT COUNT(*) FROM shops", Integer.class));
        assertEquals(
                reviewCountBefore,
                db.queryForObject("SELECT COUNT(*) FROM shop_reviews", Integer.class));

        // 실제 HTTP API로 상품·타임할인·가게·AI 요약·커뮤니티가 모두 응답되는지 검증
        HttpClient client = HttpClient.newBuilder().cookieHandler(new CookieManager()).build();
        JsonNode products = getJson(client, "/api/products");
        assertTrue(products.size() >= 4);
        boolean hasDiscounted = false;
        for (JsonNode p : products) {
            if (p.get("discount").asInt() == 20) hasDiscounted = true;
        }
        assertTrue(hasDiscounted, "타임할인(20%) 적용 상품이 포함되어야 합니다.");

        JsonNode shops = getJson(client, "/api/shops");
        assertEquals(3, shops.size(), "승인된 3개 가게만 공개 목록에 노출되어야 합니다.");
        long firstShopId = shops.get(0).get("id").asLong();
        JsonNode reviewsPayload = getJson(client, "/api/shops/" + firstShopId + "/reviews");
        assertTrue(reviewsPayload.get("reviews").size() >= 2);
        assertFalse(reviewsPayload.get("summary").get("summary").asText().isBlank());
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
