package com.campus.remarket;

import com.campus.remarket.shared.service.ContentModerationService;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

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
                "spring.datasource.url=jdbc:h2:mem:contentmoderation;MODE=MySQL;DB_CLOSE_DELAY=-1",
                "campus.notifications.initial-delay-ms=3600000",
                "campus.seed-example-members=false",
                "campus.shops.seed-selected=false",
                "campus.demo-campus.enabled=false",
                "campus.presentation-seed.enabled=true",
                "campus.ai.provider=fallback"
        })
class ContentModerationTests {
    @LocalServerPort int port;
    @Autowired ContentModerationService moderation;

    final JsonMapper json = JsonMapper.builder().build();

    @Test
    void unitChecksProfanityProhibitedItemsAndZeroFalsePositives() {
        // 정상 캠퍼스 문구 및 오탐 방지 단어는 모두 통과해야 함
        assertDoesNotThrow(() -> moderation.requireCleanText("새로운 시발점이 되도록 전공서적 팝니다.", "상품명"));
        assertDoesNotThrow(() -> moderation.requireCleanText("전자공학 실험 교재 깔끔하게 사용했습니다.", "상품 설명"));
        assertDoesNotThrow(() -> moderation.requireSafeListing("전자공학 전공서적", "인하대 정석도서관 직거래"));
        assertDoesNotThrow(() -> moderation.requireSafeListing("회원별 온도 검증", "속도 검사 완료"));
        assertDoesNotThrow(() -> moderation.requireCleanText("학교 앞 술집 추천해 주세요!", "제목"));

        // 직접 비속어 및 공백·특수문자 우회 비속어 차단
        assertThrows(IllegalArgumentException.class, () -> moderation.requireCleanText("씨발 이거 왜이래", "내용"));
        assertThrows(IllegalArgumentException.class, () -> moderation.requireCleanText("시.발 장난하냐", "댓글"));
        assertThrows(IllegalArgumentException.class, () -> moderation.requireCleanText("개 새 끼야", "리뷰 내용"));
        assertThrows(IllegalArgumentException.class, () -> moderation.requireCleanText("ㅅㅂ 진짜", "제목"));

        // 불법·거래금지 품목 차단 (공백 우회 포함)
        IllegalArgumentException e1 =
                assertThrows(
                        IllegalArgumentException.class,
                        () -> moderation.requireSafeListing("전 자 담 배 급처", "미개봉 액상 포함"));
        assertTrue(e1.getMessage().contains("담배·주류"));

        IllegalArgumentException e2 =
                assertThrows(
                        IllegalArgumentException.class,
                        () -> moderation.requireSafeListing("수면제 남은거 팝니다", "처방약 소분"));
        assertTrue(e2.getMessage().contains("의약품·마약류"));

        IllegalArgumentException e3 =
                assertThrows(
                        IllegalArgumentException.class,
                        () -> moderation.requireSafeListing("명품 미러급 레플리카 가방", "새상품"));
        assertTrue(e3.getMessage().contains("위조품·불법복제"));

        IllegalArgumentException e4 =
                assertThrows(
                        IllegalArgumentException.class,
                        () -> moderation.requireSafeListing("중간고사 대리시험 구합니다", "사례 지급"));
        assertTrue(e4.getMessage().contains("개인정보·학사부정"));

        IllegalArgumentException e5 =
                assertThrows(
                        IllegalArgumentException.class,
                        () -> moderation.requireSafeListing("장식용 도검 판매합니다", "미개봉"));
        assertTrue(e5.getMessage().contains("무기·위험물"));
    }

    @Test
    void apiRejectsProfanityAndIllegalListingsAcrossDomainsWithHttp400() throws Exception {
        HttpClient student = loginStudent("인하대학교", "20261234");
        String csrf = getCsrf(student);

        // 1. 판매글: 불법 품목(전자담배) -> 400
        var illegalSale =
                postJson(
                        student,
                        "/api/products",
                        csrf,
                        "{\"category\":\"기타\",\"name\":\"전자담배 기기 팝니다\",\"oprice\":30000,\"detail\":\"거의 새것\"}");
        assertEquals(400, illegalSale.statusCode(), illegalSale.body());
        assertTrue(illegalSale.body().contains("거래 금지·불법 품목"));

        // 2. 판매글: 비속어 -> 400
        var profaneSale =
                postJson(
                        student,
                        "/api/products",
                        csrf,
                        "{\"category\":\"전공서적\",\"name\":\"병.신 같은 책 팝니다\",\"oprice\":10000,\"detail\":\"상태 좋음\"}");
        assertEquals(400, profaneSale.statusCode(), profaneSale.body());
        assertTrue(profaneSale.body().contains("비속어"));

        // 3. 커뮤니티 게시글: 비속어 -> 400
        String staffCsrf = getJson(student, "/api/campus/events").get("csrfToken").asText();
        var profanePost =
                postJsonWithHeader(
                        student,
                        "/api/boards",
                        csrf,
                        "X-CSRF-Token",
                        staffCsrf,
                        "{\"categoryId\":1,\"title\":\"질문\",\"content\":\"이 수업 진짜 지.랄 맞네요\"}");
        assertEquals(400, profanePost.statusCode(), profanePost.body());
        assertTrue(profanePost.body().contains("비속어"));

        // 4. 학교 일정: 비속어 -> 400
        var profaneEvent =
                postJsonWithHeader(
                        student,
                        "/api/campus/events",
                        csrf,
                        "X-CSRF-Token",
                        staffCsrf,
                        "{\"title\":\"개새끼 모임\",\"start\":\"2026-12-25\",\"category\":\"행사\",\"location\":\"학생회관\",\"audience\":\"전체\"}");
        assertEquals(400, profaneEvent.statusCode(), profaneEvent.body());
        assertTrue(profaneEvent.body().contains("비속어"));

        // 5. 가게 리뷰: 비속어 -> 400
        JsonNode shops = getJson(student, "/api/shops");
        long shopId = shops.get(0).get("id").asLong();
        var profaneReview =
                postJson(
                        student,
                        "/api/shops/" + shopId + "/reviews",
                        csrf,
                        "{\"rating\":3,\"tags\":[\"가성비\"],\"content\":\"맛은 있는데 직원이 ㅅㅂ 너무 불친절해요\"}");
        assertEquals(400, profaneReview.statusCode(), profaneReview.body());
        assertTrue(profaneReview.body().contains("비속어"));

        // 6. 정상 판매글 등록 -> 201 정상 통과
        var validSale =
                postJson(
                        student,
                        "/api/products",
                        csrf,
                        "{\"category\":\"전공서적\",\"name\":\"전자공학 개론 5판\",\"oprice\":18000,\"detail\":\"새로운 시발점이 될 깨끗한 교재입니다.\"}");
        assertTrue(
                validSale.statusCode() == 200 || validSale.statusCode() == 201,
                validSale.body());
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
        String csrf = getCsrf(client);
        var res =
                postJson(
                        client,
                        "/api/members/login",
                        csrf,
                        "{\"schoolId\":"
                                + schoolId
                                + ",\"loginId\":\""
                                + loginId
                                + "\",\"password\":\"campus1234!\"}");
        assertEquals(200, res.statusCode(), res.body());
        return client;
    }

    private String getCsrf(HttpClient client) throws Exception {
        return getJson(client, "/api/security/csrf").get("token").asText();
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

    private HttpResponse<String> postJson(
            HttpClient client, String path, String csrf, String body) throws Exception {
        return postJsonWithHeader(client, path, csrf, null, null, body);
    }

    private HttpResponse<String> postJsonWithHeader(
            HttpClient client,
            String path,
            String csrf,
            String extraHeader,
            String extraValue,
            String body)
            throws Exception {
        var builder =
                HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                        .header("Content-Type", "application/json")
                        .header("X-Account-CSRF", csrf)
                        .header("X-XSRF-TOKEN", csrf);
        if (extraHeader != null && extraValue != null) {
            builder.header(extraHeader, extraValue);
        }
        return client.send(
                builder.POST(HttpRequest.BodyPublishers.ofString(body)).build(),
                HttpResponse.BodyHandlers.ofString());
    }
}
