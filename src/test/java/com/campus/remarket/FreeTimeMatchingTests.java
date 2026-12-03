package com.campus.remarket;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.net.CookieManager;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "spring.datasource.url=jdbc:h2:mem:freetime;MODE=MySQL;DB_CLOSE_DELAY=-1",
                "campus.presentation-seed.enabled=true",
                "campus.notifications.initial-delay-ms=3600000"
        })
class FreeTimeMatchingTests {
    @LocalServerPort int port;
    final JsonMapper json = JsonMapper.builder().build();

    HttpClient browser() {
        return HttpClient.newBuilder().cookieHandler(new CookieManager()).build();
    }

    URI url(String path) {
        return URI.create("http://127.0.0.1:" + port + path);
    }

    String fetchCsrf(HttpClient client) throws Exception {
        var r =
                client.send(
                        HttpRequest.newBuilder(url("/api/security/csrf")).GET().build(),
                        HttpResponse.BodyHandlers.ofString());
        assertEquals(200, r.statusCode(), r.body());
        return json.readTree(r.body()).get("token").asText();
    }

    JsonNode sendJson(
            HttpClient client,
            String method,
            String path,
            String body,
            String csrf,
            int expectedStatus)
            throws Exception {
        var b = HttpRequest.newBuilder(url(path));
        if (body != null) b.header("Content-Type", "application/json");
        if (csrf != null) b.header("X-Account-CSRF", csrf);
        var res =
                client.send(
                        b.method(
                                        method,
                                        body == null
                                                ? HttpRequest.BodyPublishers.noBody()
                                                : HttpRequest.BodyPublishers.ofString(body))
                                .build(),
                        HttpResponse.BodyHandlers.ofString());
        assertEquals(expectedStatus, res.statusCode(), res.body());
        return res.body().isBlank() ? null : json.readTree(res.body());
    }

    HttpClient loginStudent(String schoolName, String loginId) throws Exception {
        var client = browser();
        String schoolId = null;
        for (var s : sendJson(client, "GET", "/api/members/schools", null, null, 200)) {
            if (schoolName.equals(s.get("name").asText())) {
                schoolId = s.get("id").asText();
            }
        }
        assertNotNull(schoolId);
        String csrf = fetchCsrf(client);
        sendJson(
                client,
                "POST",
                "/api/members/login",
                "{\"schoolId\":"
                        + schoolId
                        + ",\"loginId\":\""
                        + loginId
                        + "\",\"password\":\"campus1234!\"}",
                csrf,
                200);
        return client;
    }

    HttpClient loginStaff(String loginId) throws Exception {
        var client = browser();
        String csrf = fetchCsrf(client);
        sendJson(
                client,
                "POST",
                "/api/members/login",
                "{\"schoolId\":null,\"loginId\":\""
                        + loginId
                        + "\",\"password\":\"campus1234!\"}",
                csrf,
                200);
        return client;
    }

    @Test
    void studentFreeTimeScheduleComputesMergedOverlapsAndSupportsOneClickReservation()
            throws Exception {
        // 1. 비로그인(401) 및 사장님(403) 접근 차단
        var guest = browser();
        sendJson(guest, "GET", "/api/freetime/me", null, null, 401);

        var owner = loginStaff("owner_italy");
        sendJson(owner, "GET", "/api/freetime/me", null, null, 403);

        // 2. 판매자(20261231) 공강 등록 및 상품 생성
        var seller = loginStudent("인하대학교", "20261231");
        // CSRF 누락 차단
        sendJson(
                seller,
                "PUT",
                "/api/freetime/me",
                "{\"slots\":[{\"dayOfWeek\":2,\"hourSlot\":13}]}",
                null,
                403);
        String sellerCsrf = fetchCsrf(seller);

        // 범위 외 요일/시간 입력 차단(400)
        sendJson(
                seller,
                "PUT",
                "/api/freetime/me",
                "{\"slots\":[{\"dayOfWeek\":7,\"hourSlot\":13}]}",
                sellerCsrf,
                400);
        sendJson(
                seller,
                "PUT",
                "/api/freetime/me",
                "{\"slots\":[{\"dayOfWeek\":2,\"hourSlot\":20}]}",
                sellerCsrf,
                400);

        JsonNode sellerSaved =
                sendJson(
                        seller,
                        "PUT",
                        "/api/freetime/me",
                        "{\"slots\":["
                                + "{\"dayOfWeek\":1,\"hourSlot\":11},"
                                + "{\"dayOfWeek\":2,\"hourSlot\":13},"
                                + "{\"dayOfWeek\":2,\"hourSlot\":14},"
                                + "{\"dayOfWeek\":4,\"hourSlot\":10}"
                                + "]}",
                        sellerCsrf,
                        200);
        assertEquals(4, sellerSaved.get("slots").size());
        assertEquals(3, sellerSaved.get("windows").size());
        assertEquals("화 13:00~15:00", sellerSaved.get("windows").get(1).get("label").asText());

        JsonNode createdSale =
                sendJson(
                        seller,
                        "POST",
                        "/api/products",
                        "{\"name\":\"공강 매칭 테스트 교재\",\"category\":\"전공서적\",\"oprice\":11000,\"location\":\"정석학술정보관 앞\",\"detail\":\"공강 직거래 환영\"}",
                        sellerCsrf,
                        200);
        assertTrue(createdSale.get("freetimeBookingEnabled").asBoolean());
        long saleId = createdSale.get("selno").asLong();

        // 공강 예약 OFF 상태로 등록한 상품
        JsonNode disabledSale =
                sendJson(
                        seller,
                        "POST",
                        "/api/products",
                        "{\"name\":\"공강 예약 꺼진 교재\",\"category\":\"전공서적\",\"oprice\":9000,\"location\":\"정문\",\"detail\":\"시간 별도 협의\",\"freetimeBookingEnabled\":false}",
                        sellerCsrf,
                        200);
        assertFalse(disabledSale.get("freetimeBookingEnabled").asBoolean());
        long disabledSaleId = disabledSale.get("selno").asLong();

        // 3. 구매자(20261234) 공강 등록 -> 화 13~15, 목 10~11 겹침 확인
        var buyer = loginStudent("인하대학교", "20261234");
        String buyerCsrf = fetchCsrf(buyer);
        sendJson(
                buyer,
                "PUT",
                "/api/freetime/me",
                "{\"slots\":["
                        + "{\"dayOfWeek\":2,\"hourSlot\":13},"
                        + "{\"dayOfWeek\":2,\"hourSlot\":14},"
                        + "{\"dayOfWeek\":3,\"hourSlot\":15},"
                        + "{\"dayOfWeek\":4,\"hourSlot\":10}"
                        + "]}",
                buyerCsrf,
                200);

        // 목록 매칭 ID에 ON 상품은 포함, OFF 상품은 제외 확인
        JsonNode listMatches =
                sendJson(buyer, "GET", "/api/freetime/matches/products", null, null, 200);
        assertEquals(4, listMatches.get("mySlotCount").asInt());
        List<Long> matchedIds = new ArrayList<>();
        for (JsonNode n : listMatches.get("matchingSaleIds")) {
            matchedIds.add(n.asLong());
        }
        assertTrue(matchedIds.contains(saleId));
        assertFalse(matchedIds.contains(disabledSaleId));

        // OFF 상품 상세 매칭은 freetimeBookingEnabled=false 이고 겹침/판매자 공강 비노출
        JsonNode disabledMatch =
                sendJson(
                        buyer,
                        "GET",
                        "/api/freetime/matches/products/" + disabledSaleId,
                        null,
                        null,
                        200);
        assertFalse(disabledMatch.get("freetimeBookingEnabled").asBoolean());
        assertEquals(0, disabledMatch.get("overlaps").size());
        assertEquals(0, disabledMatch.get("sellerWindows").size());

        // 판매자가 수정으로 다시 ON으로 켜면 즉시 매칭에 포함됨
        JsonNode reEnabled =
                sendJson(
                        seller,
                        "PUT",
                        "/api/products/" + disabledSaleId,
                        "{\"name\":\"공강 예약 꺼진 교재\",\"category\":\"전공서적\",\"oprice\":9000,\"location\":\"정문\",\"detail\":\"시간 별도 협의\",\"freetimeBookingEnabled\":true}",
                        sellerCsrf,
                        200);
        assertTrue(reEnabled.get("freetimeBookingEnabled").asBoolean());
        JsonNode reEnabledMatch =
                sendJson(
                        buyer,
                        "GET",
                        "/api/freetime/matches/products/" + disabledSaleId,
                        null,
                        null,
                        200);
        assertTrue(reEnabledMatch.get("freetimeBookingEnabled").asBoolean());
        assertEquals(2, reEnabledMatch.get("overlaps").size());

        // 상품 상세 매칭 API에서 연속 시간 병합 및 추천 약속 시간 확인
        JsonNode saleMatch =
                sendJson(buyer, "GET", "/api/freetime/matches/products/" + saleId, null, null, 200);
        assertTrue(saleMatch.get("freetimeBookingEnabled").asBoolean());
        assertEquals(2, saleMatch.get("overlaps").size());
        assertEquals("화 13:00~15:00", saleMatch.get("overlaps").get(0).get("label").asText());
        assertEquals("목 10:00~11:00", saleMatch.get("overlaps").get(1).get("label").asText());
        String suggestedMeetingTime =
                saleMatch.get("overlaps").get(0).get("nextMeetingTime").asText();
        assertTrue(suggestedMeetingTime.matches("\\d{4}-\\d{2}-\\d{2}T13:00"));

        // 4. 구매자 공강 비우기 -> 겹침 0건이지만 판매자 공강 안내는 유지
        sendJson(buyer, "PUT", "/api/freetime/me", "{\"slots\":[]}", buyerCsrf, 200);
        JsonNode emptyMatch =
                sendJson(buyer, "GET", "/api/freetime/matches/products/" + saleId, null, null, 200);
        assertEquals(0, emptyMatch.get("mySlotCount").asInt());
        assertEquals(0, emptyMatch.get("overlaps").size());
        assertEquals(3, emptyMatch.get("sellerWindows").size());

        // 5. 추천받은 nextMeetingTime으로 실제 거래 예약 성공 확인
        JsonNode reserved =
                sendJson(
                        buyer,
                        "POST",
                        "/api/trades",
                        "{\"selno\":"
                                + saleId
                                + ",\"meetingPlace\":\"정석학술정보관 앞\",\"meetingTime\":\""
                                + suggestedMeetingTime
                                + "\"}",
                        buyerCsrf,
                        200);
        assertNotNull(reserved.get("orderId").asText());
    }
}
