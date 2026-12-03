package com.campus.remarket;

import com.campus.remarket.campus.service.SchoolCatalogService;
import com.campus.remarket.member.dao.MemberDao;
import com.campus.remarket.member.dao.SchoolDao;
import com.campus.remarket.member.model.Member;
import com.campus.remarket.member.model.StudentStatus;
import com.campus.remarket.member.service.MemberService;
import com.campus.remarket.shop.dao.ShopReviewDao;
import com.campus.remarket.shop.service.ShopReviewAiAnalyzer;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.security.crypto.password.PasswordEncoder;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.net.CookieManager;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "spring.datasource.url=jdbc:h2:mem:shopreviewai;MODE=MySQL;DB_CLOSE_DELAY=-1",
                "campus.notifications.initial-delay-ms=3600000",
                "campus.ai.provider=fallback"
        })
class ShopReviewAiTests {
    @LocalServerPort int port;
    @Autowired ShopReviewDao reviewDao;
    @Autowired ShopReviewAiAnalyzer analyzer;
    @Autowired MemberDao members;
    @Autowired MemberService memberService;
    @Autowired SchoolDao schools;
    @Autowired SchoolCatalogService schoolCatalogService;
    @Autowired PasswordEncoder passwords;
    @Autowired ObjectMapper objectMapper;

    final JsonMapper json = JsonMapper.builder().build();

    HttpClient browser() {
        return HttpClient.newBuilder().cookieHandler(new CookieManager()).build();
    }

    String fetchCsrf(HttpClient client) throws Exception {
        var r =
                client.send(
                        HttpRequest.newBuilder(
                                        URI.create("http://127.0.0.1:" + port + "/api/security/csrf"))
                                .GET()
                                .build(),
                        HttpResponse.BodyHandlers.ofString());
        assertEquals(200, r.statusCode(), r.body());
        return json.readTree(r.body()).get("token").asText();
    }

    JsonNode send(
            HttpClient client,
            String method,
            String path,
            String body,
            String csrfToken,
            int expectedStatus)
            throws Exception {
        var b = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path));
        if (body != null) b.header("Content-Type", "application/json");
        if (csrfToken != null) b.header("X-Account-CSRF", csrfToken);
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
        for (var s : send(client, "GET", "/api/members/schools", null, null, 200)) {
            if (schoolName.equals(s.get("name").asText())) {
                schoolId = s.get("id").asText();
            }
        }
        assertNotNull(schoolId);
        String csrf = fetchCsrf(client);
        send(
                client,
                "POST",
                "/api/members/login",
                "{\"schoolId\":" + schoolId + ",\"loginId\":\"" + loginId + "\",\"password\":\"campus1234!\"}",
                csrf,
                200);
        return client;
    }

    HttpClient loginStaff(String loginId) throws Exception {
        var client = browser();
        String csrf = fetchCsrf(client);
        send(
                client,
                "POST",
                "/api/members/login",
                "{\"schoolId\":null,\"loginId\":\"" + loginId + "\",\"password\":\"campus1234!\"}",
                csrf,
                200);
        return client;
    }

    @Test
    void shopReviewCrudAiCachingSecurityAndCampusScope() throws Exception {
        var guest = browser();
        JsonNode shops = send(guest, "GET", "/api/shops", null, null, 200);
        assertTrue(shops.size() > 0, "기본 시드 가게가 존재해야 합니다.");
        long shopId = shops.get(0).get("id").asLong();

        // 1. 비로그인 조회는 허용, 작성은 401
        JsonNode initial = send(guest, "GET", "/api/shops/" + shopId + "/reviews", null, null, 200);
        assertEquals(0, initial.get("reviews").size());
        assertTrue(initial.get("summary").isNull());
        assertFalse(initial.get("canWrite").asBoolean());
        send(
                guest,
                "POST",
                "/api/shops/" + shopId + "/reviews",
                "{\"rating\":5,\"tags\":[\"가성비\"],\"content\":\"로그인 없이 작성 시도\"}",
                null,
                401);

        // 2. 학생 로그인 후 CSRF 없으면 403, CSRF 포함 시 리뷰 작성 + AI 요약 생성 및 DB 캐싱
        var student1 = loginStudent("인하대학교", "20261234");
        send(
                student1,
                "POST",
                "/api/shops/" + shopId + "/reviews",
                "{\"rating\":5,\"tags\":[\"가성비\"],\"content\":\"CSRF 없이 작성 시도\"}",
                null,
                403);

        String csrf1 = fetchCsrf(student1);
        JsonNode created =
                send(
                        student1,
                        "POST",
                        "/api/shops/" + shopId + "/reviews",
                        "{\"rating\":5,\"tags\":[\"가성비\",\"양많음\"],\"content\":\"부대찌개 양이 푸짐하고 가성비가 최고예요. 점심시간에는 웨이팅이 조금 있어요.\"}",
                        csrf1,
                        200);
        assertEquals(1, created.get("reviews").size());
        assertTrue(created.get("reviews").get(0).get("mine").asBoolean());
        assertNotNull(created.get("summary"));
        assertEquals(1, created.get("summary").get("reviewCount").asInt());
        assertEquals(100, created.get("summary").get("positiveRatio").asInt());
        assertEquals("RULE_FALLBACK", created.get("summary").get("provider").asText());
        assertFalse(created.get("summary").get("summary").asText().isBlank());
        long review1Id = created.get("reviews").get(0).get("reviewId").asLong();

        // DB 캐시 행 생성 및 stale=false 확인
        var cachedRecord = reviewDao.selectSummary(shopId);
        assertNotNull(cachedRecord);
        assertFalse(cachedRecord.isStale());
        assertEquals(1, cachedRecord.getReviewCount());

        // 공개 /api/shops 목록에도 평균 별점·리뷰 수 반영 확인
        JsonNode shopsAfter = send(guest, "GET", "/api/shops", null, null, 200);
        boolean foundStats = false;
        for (JsonNode s : shopsAfter) {
            if (s.get("id").asLong() == shopId) {
                assertEquals(1, s.get("reviewCount").asInt());
                assertEquals(5.0, s.get("averageRating").asDouble(), 0.01);
                foundStats = true;
            }
        }
        assertTrue(foundStats);

        // 3. 동일 학생 재작성 시 중복 행 대신 수정(upsert) 및 요약 재계산
        JsonNode updated =
                send(
                        student1,
                        "POST",
                        "/api/shops/" + shopId + "/reviews",
                        "{\"rating\":4,\"tags\":[\"친절함\",\"웨이팅있음\"],\"content\":\"사장님이 친절하고 맛있지만 점심 웨이팅은 참고해야 해요.\"}",
                        csrf1,
                        200);
        assertEquals(1, updated.get("reviews").size());
        assertEquals(review1Id, updated.get("reviews").get(0).get("reviewId").asLong());
        assertEquals(4.0, updated.get("summary").get("averageRating").asDouble(), 0.01);

        // 4. 사장님 계정은 리뷰 작성 403, 요약 조회는 200 허용
        var owner = loginStaff("owner_italy");
        String ownerCsrf = fetchCsrf(owner);
        send(
                owner,
                "POST",
                "/api/shops/" + shopId + "/reviews",
                "{\"rating\":5,\"tags\":[\"친절함\"],\"content\":\"사장님 셀프 리뷰 금지 테스트\"}",
                ownerCsrf,
                403);
        JsonNode ownerRead = send(owner, "GET", "/api/shops/" + shopId + "/reviews", null, null, 200);
        assertFalse(ownerRead.get("canWrite").asBoolean());
        assertEquals(1, ownerRead.get("summary").get("reviewCount").asInt());

        // 5. 다른 학생은 타인 리뷰 삭제 불가(403), 다른 학교 학생은 캠퍼스 격리로 404
        var inha = schools.findByName("인하대학교").orElseThrow();
        if (members.findByAccountKey(Member.accountKey(inha.getId(), "20269901")).isEmpty()) {
            members.save(
                    Member.student(
                            "20269901",
                            passwords.encode("campus1234!"),
                            "다른학생",
                            "other@inha.edu",
                            "010-2222-3333",
                            StudentStatus.ENROLLED,
                            inha));
        }
        var student2 = loginStudent("인하대학교", "20269901");
        String csrf2 = fetchCsrf(student2);
        send(student2, "DELETE", "/api/shops/" + shopId + "/reviews/" + review1Id, null, csrf2, 403);

        var inu = schools.findByName("인천대학교").orElseThrow();
        if (members.findByAccountKey(Member.accountKey(inu.getId(), "20269902")).isEmpty()) {
            members.save(
                    Member.student(
                            "20269902",
                            passwords.encode("campus1234!"),
                            "인천대학생",
                            "other@inu.ac.kr",
                            "010-4444-5555",
                            StudentStatus.ENROLLED,
                            inu));
        }
        var inuStudent = loginStudent("인천대학교", "20269902");
        send(inuStudent, "GET", "/api/shops/" + shopId + "/reviews", null, null, 404);

        // 6. 본인 리뷰 삭제 시 리뷰 0건이 되며 요약 캐시도 자동 정리
        JsonNode afterDelete =
                send(student1, "DELETE", "/api/shops/" + shopId + "/reviews/" + review1Id, null, csrf1, 200);
        assertEquals(0, afterDelete.get("reviews").size());
        assertTrue(afterDelete.get("summary").isNull());
        assertNull(reviewDao.selectSummary(shopId));
    }

    @Test
    void structuredLlmJsonParserHandlesValidFencedAndMalformedResponses() {
        var valid =
                analyzer.parseStructuredJson(
                        """
                        ```json
                        {
                          "summary": "가성비 좋고 양이 푸짐하지만 점심에는 대기가 있는 편입니다.",
                          "pros": ["가성비", "양많음", "가성비", "친절함", "청결함", "초과항목"],
                          "cons": ["점심 웨이팅"],
                          "recommendedMenus": ["부대찌개", "부대전골"]
                        }
                        ```
                        """);
        assertNotNull(valid);
        assertEquals("가성비 좋고 양이 푸짐하지만 점심에는 대기가 있는 편입니다.", valid.summary());
        assertEquals(4, valid.pros().size()); // 중복 제거 + 최대 4개 제한
        assertEquals(1, valid.cons().size());
        assertEquals(2, valid.recommendedMenus().size());

        // 깨진 JSON이나 빈 요약은 null 반환해 규칙 폴백으로 안전 전환
        assertNull(analyzer.parseStructuredJson("not json at all"));
        assertNull(analyzer.parseStructuredJson("{\"summary\": \"   \"}"));
    }

    @Test
    void concurrentFirstTimeSummaryLoadAvoidsPrimaryKeyCollision() throws Exception {
        var guest = browser();
        JsonNode shops = send(guest, "GET", "/api/shops", null, null, 200);
        long shopId = shops.get(0).get("id").asLong();

        var student = loginStudent("인하대학교", "20261234");
        String csrf = fetchCsrf(student);
        JsonNode created =
                send(
                        student,
                        "POST",
                        "/api/shops/" + shopId + "/reviews",
                        "{\"rating\":5,\"tags\":[\"가성비\"],\"content\":\"동시 최초 요약 생성 테스트용 리뷰입니다.\"}",
                        csrf,
                        200);
        long reviewId = created.get("reviews").get(0).get("reviewId").asLong();

        try {
            // 캐시 행을 제거해 최초 동시 생성 경합 상황을 재현
            reviewDao.deleteSummary(shopId);
            assertNull(reviewDao.selectSummary(shopId));

            int threads = 6;
            CountDownLatch ready = new CountDownLatch(threads);
            CountDownLatch start = new CountDownLatch(1);
            ExecutorService pool = Executors.newFixedThreadPool(threads);
            List<Future<Integer>> futures = new ArrayList<>();
            try {
                for (int i = 0; i < threads; i++) {
                    Callable<Integer> task =
                            () -> {
                                var client = browser();
                                ready.countDown();
                                assertTrue(start.await(5, TimeUnit.SECONDS));
                                var res =
                                        client.send(
                                                HttpRequest.newBuilder(
                                                                URI.create(
                                                                        "http://127.0.0.1:"
                                                                                + port
                                                                                + "/api/shops/"
                                                                                + shopId
                                                                                + "/reviews"))
                                                        .GET()
                                                        .build(),
                                                HttpResponse.BodyHandlers.ofString());
                                return res.statusCode();
                            };
                    futures.add(pool.submit(task));
                }
                assertTrue(ready.await(5, TimeUnit.SECONDS));
                start.countDown();
                for (Future<Integer> future : futures) {
                    assertEquals(200, future.get(15, TimeUnit.SECONDS));
                }
            } finally {
                pool.shutdownNow();
            }

            var savedSummary = reviewDao.selectSummary(shopId);
            assertNotNull(savedSummary);
            assertFalse(savedSummary.isStale());
            assertEquals(1, savedSummary.getReviewCount());
        } finally {
            send(student, "DELETE", "/api/shops/" + shopId + "/reviews/" + reviewId, null, csrf, 200);
        }
    }

    @Test
    void memberNameWithdrawAndSchoolRenameSyncShopReviews() throws Exception {
        var inha = schools.findByCampusCode("INHA").orElseThrow();
        String originalSchoolName = inha.getName();
        Member syncStudent =
                members.findByAccountKey(Member.accountKey(inha.getId(), "20269955"))
                        .orElseGet(
                                () ->
                                        members.save(
                                                Member.student(
                                                        "20269955",
                                                        passwords.encode("campus1234!"),
                                                        "초기닉네임",
                                                        "sync9955@inha.edu",
                                                        "010-5555-6666",
                                                        StudentStatus.ENROLLED,
                                                        inha)));

        var client = loginStudent(originalSchoolName, "20269955");
        String csrf = fetchCsrf(client);
        JsonNode shops = send(client, "GET", "/api/shops", null, null, 200);
        long shopId = shops.get(0).get("id").asLong();

        JsonNode created =
                send(
                        client,
                        "POST",
                        "/api/shops/" + shopId + "/reviews",
                        "{\"rating\":5,\"tags\":[\"친절함\"],\"content\":\"닉네임·학교명·탈퇴 동기화 검증용 리뷰입니다.\"}",
                        csrf,
                        200);
        long reviewId = created.get("reviews").get(0).get("reviewId").asLong();

        try {
            // 1. 학생 닉네임 변경 시 shop_reviews.author_name 동기화
            memberService.updateName(syncStudent.getId(), "변경된닉네임");
            assertEquals("변경된닉네임", reviewDao.selectOne(reviewId).getAuthorName());

            // 2. 학교명 변경 시 shop_reviews.school_name 동기화 (완료 후 원복)
            var currentSchool = schools.findById(inha.getId()).orElseThrow();
            schoolCatalogService.save(
                    currentSchool.getId(),
                    new SchoolCatalogService.Input(
                            "인하대학교(동기화테스트)",
                            currentSchool.getRegion(),
                            currentSchool.getAddress(),
                            currentSchool.getLatitude(),
                            currentSchool.getLongitude(),
                            currentSchool.getEmailDomain(),
                            currentSchool.getPhoto(),
                            currentSchool.getMapImage(),
                            currentSchool.getVersion()));
            assertEquals("인하대학교(동기화테스트)", reviewDao.selectOne(reviewId).getSchoolName());

            // 3. 회원 탈퇴 시 shop_reviews.author_name 익명화 ("탈퇴한 회원")
            memberService.withdraw(syncStudent.getId(), "campus1234!");
            assertEquals("탈퇴한 회원", reviewDao.selectOne(reviewId).getAuthorName());
        } finally {
            var renamed = schools.findById(inha.getId()).orElseThrow();
            if (!originalSchoolName.equals(renamed.getName())) {
                schoolCatalogService.save(
                        renamed.getId(),
                        new SchoolCatalogService.Input(
                                originalSchoolName,
                                renamed.getRegion(),
                                renamed.getAddress(),
                                renamed.getLatitude(),
                                renamed.getLongitude(),
                                renamed.getEmailDomain(),
                                renamed.getPhoto(),
                                renamed.getMapImage(),
                                renamed.getVersion()));
            }
            reviewDao.delete(reviewId);
            reviewDao.deleteSummary(shopId);
        }
    }
}
