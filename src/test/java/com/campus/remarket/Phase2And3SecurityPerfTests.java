package com.campus.remarket;

import static org.junit.jupiter.api.Assertions.*;

import com.campus.remarket.campus.service.SchoolCatalogService;
import com.campus.remarket.notification.NotificationService;
import com.campus.remarket.shop.service.ShopService;

import java.net.CookieManager;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.jdbc.Sql;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
            "spring.datasource.url=jdbc:h2:mem:phase23test;MODE=MySQL;DB_CLOSE_DELAY=-1",
            "campus.notifications.initial-delay-ms=3600000"
        })
@Sql(
        scripts = "/fixtures/staff-shop.sql",
        executionPhase = Sql.ExecutionPhase.BEFORE_TEST_CLASS)
class Phase2And3SecurityPerfTests {
    @LocalServerPort int port;
    @Autowired JdbcTemplate jdbc;
    @Autowired ShopService shopService;
    @Autowired NotificationService notificationService;
    @Autowired SchoolCatalogService schoolCatalogService;

    final JsonMapper json = JsonMapper.builder().build();

    private HttpClient browser() {
        return HttpClient.newBuilder().cookieHandler(new CookieManager()).build();
    }

    private HttpResponse<String> raw(
            HttpClient client, String method, String path, String body, String headerName, String token)
            throws Exception {
        var b = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path));
        if (body != null) b.header("Content-Type", "application/json");
        if (headerName != null && token != null) b.header(headerName, token);
        b.method(
                method,
                body == null
                        ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(body));
        return client.send(b.build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> call(
            HttpClient client, String method, String path, String body, int expected)
            throws Exception {
        var b = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path));
        SecurityTestClient.csrf(client, b, method, path, port);
        if (body != null) b.header("Content-Type", "application/json");
        b.method(
                method,
                body == null
                        ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(body));
        var res = client.send(b.build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(expected, res.statusCode(), path + ": " + res.body());
        return res;
    }

    private JsonNode data(HttpResponse<String> r) {
        return json.readTree(r.body());
    }

    private long inhaId(HttpClient client) throws Exception {
        for (var s : data(call(client, "GET", "/api/members/schools", null, 200))) {
            if ("인하대학교".equals(s.get("name").asText())) return s.get("id").asLong();
        }
        throw new AssertionError("인하대학교 not found");
    }

    private HttpClient signupAndLoginStudent(String studentNo) throws Exception {
        var client = browser();
        long schoolId = inhaId(client);
        String email = "p23_" + studentNo + "@inha.edu";
        String code =
                data(
                                call(
                                        client,
                                        "POST",
                                        "/api/members/email/code",
                                        "{\"schoolId\":" + schoolId + ",\"email\":\"" + email + "\"}",
                                        200))
                        .get("devCode")
                        .asText();
        call(
                client,
                "POST",
                "/api/members/email/verify",
                "{\"email\":\"" + email + "\",\"code\":\"" + code + "\"}",
                200);
        call(
                client,
                "POST",
                "/api/members/signup",
                "{\"schoolId\":"
                        + schoolId
                        + ",\"studentNo\":\""
                        + studentNo
                        + "\",\"password\":\"campus1234!\",\"name\":\"검증학생\",\"email\":\""
                        + email
                        + "\",\"phone\":\"010-1234-5678\",\"studentStatus\":\"ENROLLED\"}",
                201);
        call(
                client,
                "POST",
                "/api/members/login",
                "{\"schoolId\":"
                        + schoolId
                        + ",\"loginId\":\""
                        + studentNo
                        + "\",\"password\":\"campus1234!\"}",
                200);
        return client;
    }

    private HttpClient loginStaff(String loginId) throws Exception {
        var client = browser();
        call(
                client,
                "POST",
                "/api/members/login",
                "{\"loginId\":\"" + loginId + "\",\"password\":\"campus1234!\"}",
                200);
        return client;
    }

    private String securityCsrf(HttpClient client) throws Exception {
        return data(call(client, "GET", "/api/security/csrf", null, 200)).get("token").asText();
    }

    @Test
    void unifiedCsrfProtectsPreviouslyUnprotectedMutationsAndSharesSingleSessionToken()
            throws Exception {
        var seller = signupAndLoginStudent("20269101");
        var buyer = signupAndLoginStudent("20269102");

        // All three endpoints share the exact same Spring Security session CSRF token.
        String secToken = securityCsrf(seller);
        String boardToken =
                data(call(seller, "GET", "/api/boards/session", null, 200))
                        .get("csrfToken")
                        .asText();
        assertEquals(secToken, boardToken);

        // Authenticated mutations WITHOUT CSRF token must be rejected with 403.
        assertEquals(
                403,
                raw(
                                seller,
                                "POST",
                                "/api/products",
                                "{\"name\":\"무토큰 상품\",\"category\":\"전공서적\",\"oprice\":5000}",
                                null,
                                null)
                        .statusCode());
        assertEquals(
                403,
                raw(
                                seller,
                                "PUT",
                                "/api/notifications/settings",
                                "{\"email\":\"a@inha.edu\",\"phone\":\"01012345678\",\"smsEnabled\":true,\"emailEnabled\":true,\"kakaoEnabled\":true}",
                                null,
                                null)
                        .statusCode());

        // Same mutations WITH unified CSRF token succeed.
        var created =
                raw(
                        seller,
                        "POST",
                        "/api/products",
                        "{\"name\":\"CSRF 상품\",\"category\":\"전공서적\",\"oprice\":5000}",
                        "X-Account-CSRF",
                        secToken);
        assertEquals(200, created.statusCode(), created.body());
        long selno = data(created).get("selno").asLong();

        assertEquals(
                403,
                raw(
                                buyer,
                                "POST",
                                "/api/trades",
                                "{\"selno\":" + selno + "}",
                                null,
                                null)
                        .statusCode());
        String buyerToken = securityCsrf(buyer);
        var reserved =
                raw(
                        buyer,
                        "POST",
                        "/api/trades",
                        "{\"selno\":" + selno + "}",
                        "X-CSRF-Token",
                        buyerToken);
        assertEquals(200, reserved.statusCode(), reserved.body());
        String orderId = data(reserved).get("orderId").asText();

        // RatingSession also shares the same session CSRF token.
        String ratingToken =
                data(call(buyer, "GET", "/api/trades/" + orderId + "/rating", null, 200))
                        .get("csrfToken")
                        .asText();
        assertEquals(buyerToken, ratingToken);
    }

    @Test
    void productPhotoUrlRejectsDangerousSchemesAndAllowsSafePaths() throws Exception {
        var seller = signupAndLoginStudent("20269103");

        for (String dangerous :
                List.of(
                        "javascript:alert(1)",
                        "data:image/png;base64,iVBORw0KGgo=",
                        "//evil.example/a.jpg")) {
            call(
                    seller,
                    "POST",
                    "/api/products",
                    "{\"name\":\"위험URL\",\"category\":\"전공서적\",\"oprice\":1000,\"photo1\":\""
                            + dangerous
                            + "\"}",
                    400);
        }

        var safe =
                data(
                        call(
                                seller,
                                "POST",
                                "/api/products",
                                "{\"name\":\"안전URL\",\"category\":\"전공서적\",\"oprice\":1000,"
                                        + "\"photo1\":\"/preview/images/products/01-algorithm-books.jpg\","
                                        + "\"photo2\":\"https://example.com/book.jpg\"}",
                                200));
        assertEquals("/preview/images/products/01-algorithm-books.jpg", safe.get("photo1").asText());
        assertEquals("https://example.com/book.jpg", safe.get("photo2").asText());
    }

    @Test
    void locationSearchValidatesInputAndRateLimitsPerIp() throws Exception {
        var guest = browser();

        // Blank and >200-char addresses are rejected with 400 before rate-limit consumption.
        call(guest, "GET", "/api/location/search?address=%20%20", null, 400);
        String overLimit = "가".repeat(201);
        call(
                guest,
                "GET",
                "/api/location/search?address="
                        + URLEncoder.encode(overLimit, StandardCharsets.UTF_8),
                null,
                400);

        String validUrl =
                "/api/location/search?address="
                        + URLEncoder.encode("인천 미추홀구 인하로 100", StandardCharsets.UTF_8);
        for (int i = 0; i < 30; i++) {
            call(guest, "GET", validUrl, null, 200);
        }
        // 31st request within 60 seconds from the same IP is throttled with 429.
        call(guest, "GET", validUrl, null, 429);
    }

    @Test
    void shopDeleteCleansUpChangeLogsAdminLogsReactionsAndOwnerLink() throws Exception {
        var owner = loginStaff("owner1");
        var ownerHome = data(call(owner, "GET", "/api/owner/dashboard", null, 200));
        long shopId = ownerHome.get("shop").get("id").asLong();
        long version = ownerHome.get("shop").get("version").asLong();
        String ownerCsrf = ownerHome.get("csrfToken").asText();

        // Generate a shop_change_logs row via owner operations edit.
        var opEdit =
                raw(
                        owner,
                        "PUT",
                        "/api/owner/shop/operations",
                        "{\"shopphone\":\"032-111-9999\",\"bmenu\":\"아메리카노\",\"reservtime\":\"없음\","
                                + "\"busitime\":\"09:00~20:00\",\"offday\":\"없음\",\"specialevent\":\"할인\","
                                + "\"status\":\"영업중\",\"availablespace\":\"여유\",\"version\":"
                                + version
                                + "}",
                        "X-CSRF-Token",
                        ownerCsrf);
        assertEquals(200, opEdit.statusCode(), opEdit.body());

        // Generate an admin_action_logs row via admin approval toggle.
        var admin = loginStaff("admin1");
        var adminHome = data(call(admin, "GET", "/api/admin/dashboard", null, 200));
        String adminCsrf = adminHome.get("csrfToken").asText();
        long updatedVersion = data(opEdit).get("version").asLong();
        var approval =
                raw(
                        admin,
                        "PUT",
                        "/api/admin/shops/" + shopId + "/approval",
                        "{\"approved\":false,\"version\":"
                                + updatedVersion
                                + ",\"note\":\"삭제 전 테스트\"}",
                        "X-CSRF-Token",
                        adminCsrf);
        assertEquals(200, approval.statusCode(), approval.body());

        // Insert a SHOP reaction directly and verify dependent logs exist before delete.
        Long ownerMemberId =
                jdbc.queryForObject(
                        "SELECT id FROM member WHERE account_key='staff:owner1'", Long.class);
        jdbc.update(
                "UPDATE member SET shop_id=? WHERE id=?", shopId, ownerMemberId);
        jdbc.update(
                "INSERT INTO content_reactions(member_id,target_type,target_id,kind) VALUES(?,'SHOP',?,'LIKE')",
                ownerMemberId,
                shopId);
        assertTrue(
                jdbc.queryForObject(
                                "SELECT COUNT(*) FROM shop_change_logs WHERE shop_id=?",
                                Integer.class,
                                shopId)
                        >= 1);
        assertTrue(
                jdbc.queryForObject(
                                "SELECT COUNT(*) FROM admin_action_logs WHERE shop_id=?",
                                Integer.class,
                                shopId)
                        >= 1);

        // Delete must succeed cleanly without FK violation and clean up all dependent records.
        assertDoesNotThrow(() -> shopService.delete(shopId));

        assertEquals(
                0,
                jdbc.queryForObject(
                        "SELECT COUNT(*) FROM shops WHERE shopId=?", Integer.class, shopId));
        assertEquals(
                0,
                jdbc.queryForObject(
                        "SELECT COUNT(*) FROM shop_change_logs WHERE shop_id=?",
                        Integer.class,
                        shopId));
        assertEquals(
                0,
                jdbc.queryForObject(
                        "SELECT COUNT(*) FROM admin_action_logs WHERE shop_id=?",
                        Integer.class,
                        shopId));
        assertEquals(
                0,
                jdbc.queryForObject(
                        "SELECT COUNT(*) FROM content_reactions WHERE target_type='SHOP' AND target_id=?",
                        Integer.class,
                        shopId));
        assertNull(
                jdbc.queryForObject(
                        "SELECT shop_id FROM member WHERE id=?", Long.class, ownerMemberId));
    }

    @Test
    void batchNotificationsSchoolMemberCountsAndUnifiedProfileQueriesReturnAccurateResults()
            throws Exception {
        var seller = signupAndLoginStudent("20269104");
        var buyer1 = signupAndLoginStudent("20269105");
        var buyer2 = signupAndLoginStudent("20269106");

        // Create two products for seller and reserve both -> creates 2 notices with 3 deliveries each.
        long sale1 =
                data(
                                call(
                                        seller,
                                        "POST",
                                        "/api/products",
                                        "{\"name\":\"배치알림1\",\"category\":\"전공서적\",\"oprice\":8000}",
                                        200))
                        .get("selno")
                        .asLong();
        long sale2 =
                data(
                                call(
                                        seller,
                                        "POST",
                                        "/api/products",
                                        "{\"name\":\"배치알림2\",\"category\":\"전공서적\",\"oprice\":9000}",
                                        200))
                        .get("selno")
                        .asLong();
        String order1 =
                data(call(buyer1, "POST", "/api/trades", "{\"selno\":" + sale1 + "}", 200))
                        .get("orderId")
                        .asText();
        String order2 =
                data(call(buyer2, "POST", "/api/trades", "{\"selno\":" + sale2 + "}", 200))
                        .get("orderId")
                        .asText();

        Long sellerMemberId =
                jdbc.queryForObject(
                        "SELECT member_id FROM student WHERE unisno='20269104'", Long.class);
        var notices = notificationService.list(sellerMemberId);
        assertEquals(2, notices.size());
        for (var notice : notices) {
            var deliveries = (List<?>) notice.get("deliveries");
            assertEquals(3, deliveries.size());
        }

        // Verify grouped SchoolCatalogService.list() member counts match direct SQL COUNT(*).
        var catalog = schoolCatalogService.list();
        var inhaView =
                catalog.stream().filter(s -> "인하대학교".equals(s.name())).findFirst().orElseThrow();
        Long expectedMembers =
                jdbc.queryForObject(
                        "SELECT COUNT(*) FROM member WHERE school_id=?",
                        Long.class,
                        inhaView.id());
        assertEquals(expectedMembers, inhaView.members());

        // Complete both trades and leave 1 score review + 1 legacy manner rating for seller.
        call(seller, "POST", "/api/trades/" + order1 + "/complete", null, 200);
        call(seller, "POST", "/api/trades/" + order2 + "/complete", null, 200);

        String buyer1RatingCsrf =
                data(call(buyer1, "GET", "/api/trades/" + order1 + "/rating", null, 200))
                        .get("csrfToken")
                        .asText();
        var legacyRating =
                raw(
                        buyer1,
                        "POST",
                        "/api/trades/" + order1 + "/rating",
                        "{\"feedback\":\"GOOD\",\"csrfToken\":\"" + buyer1RatingCsrf + "\"}",
                        "X-CSRF-Token",
                        buyer1RatingCsrf);
        assertEquals(200, legacyRating.statusCode(), legacyRating.body());

        // Slight timestamp distinction is guaranteed because order2 review is inserted after order1.
        String buyer2Csrf = securityCsrf(buyer2);
        var scoreReview =
                raw(
                        buyer2,
                        "POST",
                        "/api/reviews",
                        "{\"orderId\":\""
                                + order2
                                + "\",\"score\":5,\"attitude\":\"친절매너\",\"content\":\"최고였어요\"}",
                        "X-CSRF-Token",
                        buyer2Csrf);
        assertEquals(200, scoreReview.statusCode(), scoreReview.body());

        // Profile uses SQL-filtered seller listings + single UNION ALL allReviews query.
        var profile = data(call(seller, "GET", "/api/profiles/me", null, 200));
        assertEquals(2, profile.get("listings").size());
        for (var listing : profile.get("listings")) {
            assertEquals(sellerMemberId.longValue(), listing.get("sellerMemberId").asLong());
        }
        var reviews = profile.get("reviews");
        assertEquals(2, reviews.size());
        assertEquals("SCORE", reviews.get(0).get("feedback").asText());
        assertEquals(5, reviews.get(0).get("score").asInt());
        assertEquals("GOOD", reviews.get(1).get("feedback").asText());
        assertEquals(2, profile.get("summary").get("total").asInt());
        assertEquals(2, profile.get("summary").get("good").asInt());

        // Admin dashboard uses countAll() + single-pass 7-day trade histogram cleanly.
        var admin = loginStaff("admin1");
        var adminDash = data(call(admin, "GET", "/api/admin/dashboard", null, 200));
        Long expectedSalesCount = jdbc.queryForObject("SELECT COUNT(*) FROM sales", Long.class);
        assertEquals(expectedSalesCount.longValue(), adminDash.get("counts").get("sales").asLong());
        assertEquals(7, adminDash.get("days").size());
    }
}
