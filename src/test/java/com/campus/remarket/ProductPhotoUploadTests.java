package com.campus.remarket;

import com.campus.remarket.market.service.ProductPhotoCleanupJob;
import com.campus.remarket.market.service.ProductPhotos;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.ByteArrayOutputStream;
import java.net.CookieManager;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.attribute.FileTime;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "spring.datasource.url=jdbc:h2:mem:productphotos;MODE=MySQL;DB_CLOSE_DELAY=-1",
                "campus.upload-dir=build/test-product-uploads",
                "campus.notifications.initial-delay-ms=3600000"
        })
class ProductPhotoUploadTests {
    private static final byte[] PNG_1X1 =
            Base64.getDecoder()
                    .decode(
                            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO7Z0XQAAAAASUVORK5CYII=");

    @LocalServerPort int port;
    @Autowired ProductPhotos productPhotos;
    @Autowired ProductPhotoCleanupJob cleanupJob;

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

    HttpResponse<String> uploadPhoto(
            HttpClient client, byte[] bytes, String filename, String contentType, String csrf)
            throws Exception {
        String boundary = "----CampusPhoto" + UUID.randomUUID().toString().replace("-", "");
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(("--" + boundary + "\r\n").getBytes(StandardCharsets.UTF_8));
        out.write(
                ("Content-Disposition: form-data; name=\"photo\"; filename=\""
                                + filename
                                + "\"\r\n")
                        .getBytes(StandardCharsets.UTF_8));
        out.write(("Content-Type: " + contentType + "\r\n\r\n").getBytes(StandardCharsets.UTF_8));
        out.write(bytes);
        out.write(("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));

        var req =
                HttpRequest.newBuilder(url("/api/products/photos"))
                        .header("Content-Type", "multipart/form-data; boundary=" + boundary);
        if (csrf != null) {
            req.header("X-Account-CSRF", csrf);
        }
        return client.send(
                req.POST(HttpRequest.BodyPublishers.ofByteArray(out.toByteArray())).build(),
                HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void studentCanUploadServeAndAttachProductPhotoWithStrictTenMbAndTypeValidation()
            throws Exception {
        // 1. 비로그인(401) 및 사장님(403) 업로드 차단
        var guest = browser();
        assertEquals(
                401, uploadPhoto(guest, PNG_1X1, "camera.png", "image/png", null).statusCode());

        var owner = loginStaff("owner_italy");
        String ownerCsrf = fetchCsrf(owner);
        assertEquals(
                403,
                uploadPhoto(owner, PNG_1X1, "camera.png", "image/png", ownerCsrf).statusCode());

        // 2. 학생 로그인 후 CSRF 누락 시 403 차단
        var student = loginStudent("인하대학교", "20261234");
        assertEquals(
                403, uploadPhoto(student, PNG_1X1, "camera.png", "image/png", null).statusCode());

        String csrf = fetchCsrf(student);

        // 3. 정상 PNG 업로드 -> 201, URL 조회 -> 200 + 원본 바이트 + nosniff
        var ok = uploadPhoto(student, PNG_1X1, "camera.png", "image/png", csrf);
        assertEquals(201, ok.statusCode(), ok.body());
        JsonNode uploaded = json.readTree(ok.body());
        String photoUrl = uploaded.get("url").asText();
        assertTrue(photoUrl.startsWith("/api/products/photo/"));
        assertTrue(photoUrl.endsWith(".png"));

        var served =
                guest.send(
                        HttpRequest.newBuilder(url(photoUrl)).GET().build(),
                        HttpResponse.BodyHandlers.ofByteArray());
        assertEquals(200, served.statusCode());
        assertEquals("image/png", served.headers().firstValue("content-type").orElse(""));
        assertEquals("nosniff", served.headers().firstValue("x-content-type-options").orElse(""));
        assertArrayEquals(PNG_1X1, served.body());

        // 업로드한 URL로 실제 상품 등록 성공 확인
        JsonNode created =
                sendJson(
                        student,
                        "POST",
                        "/api/products",
                        "{\"name\":\"카메라 촬영 테스트 상품\",\"category\":\"전공서적\",\"oprice\":12000,\"location\":\"정문\",\"detail\":\"사진 업로드 확인\",\"photo1\":\""
                                + photoUrl
                                + "\"}",
                        csrf,
                        200);
        assertEquals(photoUrl, created.get("photo1").asText());

        // 4. 확장자 없는 모바일 카메라 파일명(blob)도 Content-Type + 실제 이미지 바이트 검증으로 허용
        var mobileBlob = uploadPhoto(student, PNG_1X1, "blob", "image/png", csrf);
        assertEquals(201, mobileBlob.statusCode(), mobileBlob.body());

        // 5. 정확히 10MB(10MB 미만 위반) 및 10MB 초과 업로드 -> 413 거부
        var exactTenMb =
                uploadPhoto(
                        student,
                        new byte[(int) ProductPhotos.MAX_BYTES],
                        "exact10mb.png",
                        "image/png",
                        csrf);
        assertEquals(413, exactTenMb.statusCode(), exactTenMb.body());

        var overTenMb =
                uploadPhoto(
                        student,
                        new byte[(int) ProductPhotos.MAX_BYTES + 1],
                        "over10mb.png",
                        "image/png",
                        csrf);
        assertEquals(413, overTenMb.statusCode(), overTenMb.body());

        // 6. 이미지가 아닌 파일 / 확장자 위조 텍스트 파일 -> 400 거부
        var textFile =
                uploadPhoto(
                        student,
                        "not an image".getBytes(StandardCharsets.UTF_8),
                        "note.txt",
                        "text/plain",
                        csrf);
        assertEquals(400, textFile.statusCode(), textFile.body());

        var fakePng =
                uploadPhoto(
                        student,
                        "fake png content".getBytes(StandardCharsets.UTF_8),
                        "fake.png",
                        "image/png",
                        csrf);
        assertEquals(400, fakePng.statusCode(), fakePng.body());

        // 7. 경로 조작 파일명 차단
        assertNull(productPhotos.load("../secret.png"));
        assertFalse(productPhotos.deleteByUrl("/preview/images/products/01-algorithm-books.jpg"));
    }

    private int photoStatus(HttpClient client, String photoUrl) throws Exception {
        return client.send(
                        HttpRequest.newBuilder(url(photoUrl)).GET().build(),
                        HttpResponse.BodyHandlers.discarding())
                .statusCode();
    }

    private String uploadPngAndGetUrl(HttpClient student, String csrf, String filename)
            throws Exception {
        var res = uploadPhoto(student, PNG_1X1, filename, "image/png", csrf);
        assertEquals(201, res.statusCode(), res.body());
        return json.readTree(res.body()).get("url").asText();
    }

    @Test
    void deletingOrUpdatingListingAndOrphanJobCleanUpUnreferencedProductPhotos() throws Exception {
        var guest = browser();
        var student = loginStudent("인하대학교", "20261234");
        String csrf = fetchCsrf(student);

        // 1. 판매글 수정 시 제거된 사진 파일은 커밋 후 삭제되고, 유지된 사진은 보존된다
        String keptUrl = uploadPngAndGetUrl(student, csrf, "kept.png");
        String removedUrl = uploadPngAndGetUrl(student, csrf, "removed.png");
        JsonNode listing =
                sendJson(
                        student,
                        "POST",
                        "/api/products",
                        "{\"name\":\"사진 정리 테스트 상품\",\"category\":\"전공서적\",\"oprice\":15000,\"location\":\"정문\",\"detail\":\"테스트\",\"photo1\":\""
                                + keptUrl
                                + "\",\"photo2\":\""
                                + removedUrl
                                + "\"}",
                        csrf,
                        200);
        long selno = listing.get("selno").asLong();
        assertEquals(200, photoStatus(guest, keptUrl));
        assertEquals(200, photoStatus(guest, removedUrl));

        sendJson(
                student,
                "PUT",
                "/api/products/" + selno,
                "{\"name\":\"사진 정리 테스트 상품\",\"category\":\"전공서적\",\"oprice\":15000,\"location\":\"정문\",\"detail\":\"테스트\",\"photo1\":\""
                        + keptUrl
                        + "\"}",
                csrf,
                200);
        assertEquals(200, photoStatus(guest, keptUrl));
        assertEquals(404, photoStatus(guest, removedUrl));

        // 2. 판매글 삭제 시 연결된 업로드 사진 파일도 함께 영구 삭제된다
        sendJson(student, "DELETE", "/api/products/" + selno, null, csrf, 200);
        assertEquals(404, photoStatus(guest, keptUrl));

        // 3. 두 글이 같은 사진 URL을 참조할 때는 첫 글 삭제 시 파일 유지, 마지막 글 삭제 시 파일 삭제
        String sharedUrl = uploadPngAndGetUrl(student, csrf, "shared.png");
        long shared1 =
                sendJson(
                                student,
                                "POST",
                                "/api/products",
                                "{\"name\":\"공유 사진 글 1\",\"category\":\"전공서적\",\"oprice\":5000,\"location\":\"정문\",\"detail\":\"1\",\"photo1\":\""
                                        + sharedUrl
                                        + "\"}",
                                csrf,
                                200)
                        .get("selno")
                        .asLong();
        long shared2 =
                sendJson(
                                student,
                                "POST",
                                "/api/products",
                                "{\"name\":\"공유 사진 글 2\",\"category\":\"전공서적\",\"oprice\":6000,\"location\":\"정문\",\"detail\":\"2\",\"photo1\":\""
                                        + sharedUrl
                                        + "\"}",
                                csrf,
                                200)
                        .get("selno")
                        .asLong();

        sendJson(student, "DELETE", "/api/products/" + shared1, null, csrf, 200);
        assertEquals(200, photoStatus(guest, sharedUrl));

        sendJson(student, "DELETE", "/api/products/" + shared2, null, csrf, 200);
        assertEquals(404, photoStatus(guest, sharedUrl));

        // 4. 고아 파일 청소 잡은 24시간 지난 미참조 파일만 삭제하고, 최근 업로드·참조 중인 파일은 보호한다
        String oldOrphanUrl = uploadPngAndGetUrl(student, csrf, "old-orphan.png");
        String freshOrphanUrl = uploadPngAndGetUrl(student, csrf, "fresh-orphan.png");
        String attachedUrl = uploadPngAndGetUrl(student, csrf, "attached.png");
        long attachedId =
                sendJson(
                                student,
                                "POST",
                                "/api/products",
                                "{\"name\":\"정상 참조 상품\",\"category\":\"전공서적\",\"oprice\":9000,\"location\":\"정문\",\"detail\":\"참조\",\"photo1\":\""
                                        + attachedUrl
                                        + "\"}",
                                csrf,
                                200)
                        .get("selno")
                        .asLong();

        Path oldOrphanFile =
                Paths.get(
                        "build/test-product-uploads/products",
                        productPhotos.extractManagedName(oldOrphanUrl));
        Path attachedFile =
                Paths.get(
                        "build/test-product-uploads/products",
                        productPhotos.extractManagedName(attachedUrl));
        FileTime twentyFiveHoursAgo = FileTime.from(Instant.now().minus(Duration.ofHours(25)));
        Files.setLastModifiedTime(oldOrphanFile, twentyFiveHoursAgo);
        Files.setLastModifiedTime(attachedFile, twentyFiveHoursAgo);

        int purged = cleanupJob.cleanOrphans(Duration.ofHours(24));
        assertTrue(purged >= 1);
        assertEquals(404, photoStatus(guest, oldOrphanUrl));
        assertEquals(200, photoStatus(guest, freshOrphanUrl));
        assertEquals(200, photoStatus(guest, attachedUrl));

        // 테스트 후 정리
        sendJson(student, "DELETE", "/api/products/" + attachedId, null, csrf, 200);
        assertEquals(404, photoStatus(guest, attachedUrl));
    }
}
