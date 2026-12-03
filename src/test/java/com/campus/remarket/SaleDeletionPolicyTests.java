package com.campus.remarket;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.ByteArrayOutputStream;
import java.net.CookieManager;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "spring.datasource.url=jdbc:h2:mem:saledelete;MODE=MySQL;DB_CLOSE_DELAY=-1",
                "campus.upload-dir=build/test-saledelete-uploads",
                "campus.presentation-seed.enabled=true",
                "campus.notifications.initial-delay-ms=3600000"
        })
class SaleDeletionPolicyTests {
    private static final byte[] PNG_1X1 =
            Base64.getDecoder()
                    .decode(
                            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO7Z0XQAAAAASUVORK5CYII=");

    @LocalServerPort int port;
    @Autowired JdbcTemplate jdbc;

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
            String idempotencyKey,
            int expectedStatus)
            throws Exception {
        var b = HttpRequest.newBuilder(url(path));
        if (body != null) b.header("Content-Type", "application/json");
        if (csrf != null) b.header("X-Account-CSRF", csrf);
        if (idempotencyKey != null) b.header("Idempotency-Key", idempotencyKey);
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
        for (var s : sendJson(client, "GET", "/api/members/schools", null, null, null, 200)) {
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
                null,
                200);
        return client;
    }

    String uploadPng(HttpClient client, String csrf, String filename) throws Exception {
        String boundary = "----CampusDeleteTest" + UUID.randomUUID().toString().replace("-", "");
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(("--" + boundary + "\r\n").getBytes(StandardCharsets.UTF_8));
        out.write(
                ("Content-Disposition: form-data; name=\"photo\"; filename=\""
                                + filename
                                + "\"\r\n")
                        .getBytes(StandardCharsets.UTF_8));
        out.write("Content-Type: image/png\r\n\r\n".getBytes(StandardCharsets.UTF_8));
        out.write(PNG_1X1);
        out.write(("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));

        var req =
                HttpRequest.newBuilder(url("/api/products/photos"))
                        .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                        .header("X-Account-CSRF", csrf)
                        .POST(HttpRequest.BodyPublishers.ofByteArray(out.toByteArray()))
                        .build();
        var res = client.send(req, HttpResponse.BodyHandlers.ofString());
        assertEquals(201, res.statusCode(), res.body());
        return json.readTree(res.body()).get("url").asText();
    }

    int getStatus(HttpClient client, String path) throws Exception {
        return client.send(
                        HttpRequest.newBuilder(url(path)).GET().build(),
                        HttpResponse.BodyHandlers.discarding())
                .statusCode();
    }

    @Test
    void canceledReservationSaleDeletesCleanlyWithDependenciesAndPhotoWhileReservedAndCompletedAreProtected()
            throws Exception {
        var seller = loginStudent("인하대학교", "20261234");
        var buyer = loginStudent("인하대학교", "20261231");
        var guest = browser();
        String sellerCsrf = fetchCsrf(seller);
        String buyerCsrf = fetchCsrf(buyer);

        // 1. 사진 포함 판매글 등록 + 멱등키 포함 예약
        String photoUrl = uploadPng(seller, sellerCsrf, "canceled-sale.png");
        assertEquals(200, getStatus(guest, photoUrl));

        long cancelableSaleId =
                sendJson(
                                seller,
                                "POST",
                                "/api/products",
                                "{\"name\":\"예약 취소 삭제 검증 상품\",\"category\":\"전공서적\",\"oprice\":12000,\"location\":\"정문\",\"detail\":\"테스트\",\"photo1\":\""
                                        + photoUrl
                                        + "\"}",
                                sellerCsrf,
                                null,
                                200)
                        .get("selno")
                        .asLong();

        JsonNode reserved =
                sendJson(
                        buyer,
                        "POST",
                        "/api/trades",
                        "{\"selno\":" + cancelableSaleId + ",\"meetingPlace\":\"정석학술정보관 앞\"}",
                        buyerCsrf,
                        UUID.randomUUID().toString(),
                        200);
        String canceledOrderId = reserved.get("orderId").asText();

        assertEquals(
                1,
                jdbc.queryForObject(
                        "SELECT COUNT(*) FROM trade_orders WHERE selno=?",
                        Integer.class,
                        cancelableSaleId));
        assertEquals(
                1,
                jdbc.queryForObject(
                        "SELECT COUNT(*) FROM reservation_requests WHERE order_id=?",
                        Integer.class,
                        canceledOrderId));
        assertTrue(
                jdbc.queryForObject(
                                "SELECT COUNT(*) FROM seller_notifications WHERE sale_id=?",
                                Integer.class,
                                cancelableSaleId)
                        >= 1);
        assertTrue(
                jdbc.queryForObject(
                                "SELECT COUNT(*) FROM notification_deliveries WHERE notification_id IN (SELECT notification_id FROM seller_notifications WHERE sale_id=?)",
                                Integer.class,
                                cancelableSaleId)
                        >= 1);

        // 2. 예약 진행 중(RESERVED)에는 삭제 불가
        JsonNode blockedReserved =
                sendJson(
                        seller,
                        "DELETE",
                        "/api/products/" + cancelableSaleId,
                        null,
                        sellerCsrf,
                        null,
                        400);
        assertTrue(blockedReserved.get("message").asText().contains("예약을 취소"));
        assertEquals(200, getStatus(guest, photoUrl));

        // 3. 예약 취소 후 판매글 삭제 -> DB 연관 행과 업로드 사진 파일 모두 정리
        sendJson(
                buyer,
                "POST",
                "/api/trades/" + canceledOrderId + "/cancel",
                null,
                buyerCsrf,
                null,
                200);
        sendJson(seller, "DELETE", "/api/products/" + cancelableSaleId, null, sellerCsrf, null, 200);

        assertEquals(404, getStatus(guest, "/api/products/" + cancelableSaleId));
        assertEquals(404, getStatus(guest, photoUrl));
        assertEquals(
                0,
                jdbc.queryForObject(
                        "SELECT COUNT(*) FROM sales WHERE selno=?",
                        Integer.class,
                        cancelableSaleId));
        assertEquals(
                0,
                jdbc.queryForObject(
                        "SELECT COUNT(*) FROM trade_orders WHERE selno=?",
                        Integer.class,
                        cancelableSaleId));
        assertEquals(
                0,
                jdbc.queryForObject(
                        "SELECT COUNT(*) FROM reservation_requests WHERE order_id=?",
                        Integer.class,
                        canceledOrderId));
        assertEquals(
                0,
                jdbc.queryForObject(
                        "SELECT COUNT(*) FROM seller_notifications WHERE sale_id=?",
                        Integer.class,
                        cancelableSaleId));
        assertEquals(
                0,
                jdbc.queryForObject(
                        "SELECT COUNT(*) FROM notification_deliveries WHERE notification_id IN (SELECT notification_id FROM seller_notifications WHERE sale_id=?)",
                        Integer.class,
                        cancelableSaleId));

        // 4. 거래 완료(COMPLETED)된 판매글은 후기·매너온도 보존을 위해 삭제 불가
        long completedSaleId =
                sendJson(
                                seller,
                                "POST",
                                "/api/products",
                                "{\"name\":\"거래 완료 보호 상품\",\"category\":\"전공서적\",\"oprice\":18000,\"location\":\"정문\",\"detail\":\"완료 테스트\"}",
                                sellerCsrf,
                                null,
                                200)
                        .get("selno")
                        .asLong();
        String completedOrderId =
                sendJson(
                                buyer,
                                "POST",
                                "/api/trades",
                                "{\"selno\":" + completedSaleId + ",\"meetingPlace\":\"학생회관 앞\"}",
                                buyerCsrf,
                                UUID.randomUUID().toString(),
                                200)
                        .get("orderId")
                        .asText();
        sendJson(
                buyer,
                "POST",
                "/api/trades/" + completedOrderId + "/complete",
                null,
                buyerCsrf,
                null,
                200);

        JsonNode blockedCompleted =
                sendJson(
                        seller,
                        "DELETE",
                        "/api/products/" + completedSaleId,
                        null,
                        sellerCsrf,
                        null,
                        400);
        assertTrue(blockedCompleted.get("message").asText().contains("거래 완료"));
        assertEquals(
                1,
                jdbc.queryForObject(
                        "SELECT COUNT(*) FROM sales WHERE selno=?",
                        Integer.class,
                        completedSaleId));
    }
}
