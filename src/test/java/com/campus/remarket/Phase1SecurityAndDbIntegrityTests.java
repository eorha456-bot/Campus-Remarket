package com.campus.remarket;

import com.campus.remarket.board.dto.BoardCommentDto;
import com.campus.remarket.board.dto.BoardDto;
import com.campus.remarket.board.service.BoardService;
import com.campus.remarket.campus.service.SchoolCatalogService;
import com.campus.remarket.config.SchemaIntegrityDao;
import com.campus.remarket.config.SchemaIntegrityMigration;
import com.campus.remarket.market.dto.SalesDto;
import com.campus.remarket.market.service.SalesService;
import com.campus.remarket.member.dao.MemberDao;
import com.campus.remarket.member.dao.SchoolDao;
import com.campus.remarket.member.model.Member;
import com.campus.remarket.member.model.School;
import com.campus.remarket.member.model.StudentStatus;
import com.campus.remarket.member.service.LoginAttempts;
import com.campus.remarket.member.service.StudentMemberLink;
import com.campus.remarket.shop.dto.ShopDto;
import com.campus.remarket.shop.service.ShopService;

import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.SqlSessionFactoryBuilder;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.net.CookieManager;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
            "spring.datasource.url=jdbc:h2:mem:phase1integrity;MODE=MySQL;DB_CLOSE_DELAY=-1",
            "campus.upload-dir=build/test-phase1-uploads"
        })
class Phase1SecurityAndDbIntegrityTests {
    @LocalServerPort int port;
    @Autowired JdbcTemplate db;
    @Autowired MemberDao members;
    @Autowired SchoolDao schools;
    @Autowired StudentMemberLink studentLink;
    @Autowired PasswordEncoder passwords;
    @Autowired SchoolCatalogService schoolCatalog;
    @Autowired SalesService sales;
    @Autowired BoardService boards;
    @Autowired ShopService shops;

    private static final byte[] ONE_PIXEL_PNG =
            Base64.getDecoder()
                    .decode(
                            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+j6iUAAAAASUVORK5CYII=");

    @Test
    void schemaIntegrityMigrationUpgradesLegacyTablesIdempotently() throws Exception {
        var legacyDb =
                new JdbcTemplate(
                        new DriverManagerDataSource(
                                "jdbc:h2:mem:legacyphase1;MODE=MySQL;DB_CLOSE_DELAY=-1",
                                "sa",
                                ""));
        legacyDb.execute(
                "CREATE TABLE member(id BIGINT AUTO_INCREMENT PRIMARY KEY, login_id VARCHAR(30) NOT NULL)");
        legacyDb.execute(
                "CREATE TABLE trade_reviews(review_id BIGINT AUTO_INCREMENT PRIMARY KEY, order_id VARCHAR(50) NOT NULL)");
        legacyDb.update("INSERT INTO member(login_id) VALUES('legacy-user')");

        var configuration =
                new Configuration(
                        new Environment(
                                "test",
                                new JdbcTransactionFactory(),
                                legacyDb.getDataSource()));
        configuration.setDatabaseId("h2");
        var resource = new ClassPathResource("mappers/SchemaIntegrityMapper.xml");
        try (var input = resource.getInputStream()) {
            new XMLMapperBuilder(
                            input,
                            configuration,
                            resource.toString(),
                            configuration.getSqlFragments())
                    .parse();
        }
        try (var session =
                new SqlSessionFactoryBuilder().build(configuration).openSession(true)) {
            var migration =
                    new SchemaIntegrityMigration(session.getMapper(SchemaIntegrityDao.class));
            migration.migrate();
            migration.migrate();
            assertEquals(
                    0L,
                    legacyDb.queryForObject(
                            "SELECT credentials_version FROM member WHERE login_id='legacy-user'",
                            Long.class));
            String order64 = "o".repeat(64);
            legacyDb.update("INSERT INTO trade_reviews(order_id) VALUES(?)", order64);
            assertEquals(
                    order64,
                    legacyDb.queryForObject("SELECT order_id FROM trade_reviews", String.class));
        }
    }

    @Test
    void loginAttemptsEvictsOldEntriesInsteadOfGlobalLockout() {
        var attempts = new LoginAttempts();
        for (int i = 0; i < 10_050; i++) {
            attempts.failed("10.0.0.1", 1L, "attacker-" + i);
        }
        assertDoesNotThrow(() -> attempts.check("10.0.0.2", 1L, "innocent-user"));
        for (int i = 0; i < 5; i++) {
            attempts.failed("10.0.0.2", 1L, "innocent-user");
        }
        var blocked =
                assertThrows(
                        ResponseStatusException.class,
                        () -> attempts.check("10.0.0.2", 1L, "innocent-user"));
        assertEquals(429, blocked.getStatusCode().value());
    }

    @Test
    void schoolUsageIncludesEventsAndSchoolRenameSyncsComments() {
        var created =
                schoolCatalog.save(
                        null,
                        new SchoolCatalogService.Input(
                                "테스트대학교",
                                "인천",
                                "인천 테스트로 1",
                                new BigDecimal("37.4500000"),
                                new BigDecimal("126.6500000"),
                                "phase1test.ac.kr",
                                null,
                                null,
                                null));
        School school = schools.findById(created.id()).orElseThrow();
        Member author =
                members.save(
                        Member.student(
                                "20268801",
                                passwords.encode("Pass1234!"),
                                "행사학생",
                                "event-student@phase1test.ac.kr",
                                "010-1111-2222",
                                StudentStatus.ENROLLED,
                                school));
        db.update(
                "INSERT INTO student_campus_events(school_id,author_member_id,title,event_date,category,location,audience) VALUES(?,?,?,?,?,?,?)",
                school.getId(),
                author.getId(),
                "테스트 행사",
                LocalDate.of(2026, 12, 1),
                "학사",
                "본관",
                "전체");
        db.update(
                "INSERT INTO board_posts(school_id,category_id,writer,author_member_id,author_name,school_name,title,content) VALUES(?,6,?,?,?,?,'제목','내용')",
                school.getId(),
                "20268801",
                author.getId(),
                author.getName(),
                school.getName());
        Long postId =
                db.queryForObject(
                        "SELECT MAX(post_id) FROM board_posts WHERE author_member_id=?",
                        Long.class,
                        author.getId());
        db.update(
                "INSERT INTO board_comments(post_id,member_id,author_name,school_name,content) VALUES(?,?,?,?,?)",
                postId,
                author.getId(),
                author.getName(),
                school.getName(),
                "댓글 내용");

        var renamed =
                schoolCatalog.save(
                        school.getId(),
                        new SchoolCatalogService.Input(
                                "변경된테스트대학교",
                                "인천",
                                "인천 테스트로 1",
                                new BigDecimal("37.4500000"),
                                new BigDecimal("126.6500000"),
                                "phase1test.ac.kr",
                                null,
                                null,
                                school.getVersion()));
        assertEquals(
                "변경된테스트대학교",
                db.queryForObject(
                        "SELECT school_name FROM board_posts WHERE post_id=?",
                        String.class,
                        postId));
        assertEquals(
                "변경된테스트대학교",
                db.queryForObject(
                        "SELECT school_name FROM board_comments WHERE post_id=?",
                        String.class,
                        postId));

        db.update("DELETE FROM board_posts WHERE post_id=?", postId);
        db.update(
                "UPDATE member SET school_id=NULL WHERE id=?", author.getId());
        var conflict =
                assertThrows(
                        ResponseStatusException.class,
                        () -> schoolCatalog.delete(renamed.id(), renamed.version()));
        assertEquals(409, conflict.getStatusCode().value());

        db.update("DELETE FROM student_campus_events WHERE school_id=?", renamed.id());
        assertDoesNotThrow(() -> schoolCatalog.delete(renamed.id(), renamed.version()));
    }

    @Test
    void deletingSalePostCommentAndShopCleansUpReactionsAndOwnerShopId() {
        School inha = schools.findByCampusCode("INHA").orElseThrow();
        Member liker =
                members.save(
                        Member.student(
                                "20268811",
                                passwords.encode("Pass1234!"),
                                "반응학생",
                                "liker8811@inha.edu",
                                "010-2222-3333",
                                StudentStatus.ENROLLED,
                                inha));
        studentLink.link(liker);

        SalesDto sale = new SalesDto();
        sale.setSeller("20268811");
        sale.setSellerMemberId(liker.getId());
        sale.setCategory("전공서적");
        sale.setName("반응정리 테스트 교재");
        sale.setOprice(12000);
        sales.insert(sale);
        db.update(
                "INSERT INTO content_reactions(member_id,target_type,target_id,kind) VALUES(?,'SALE',?,'LIKE')",
                liker.getId(),
                sale.getSelno());
        sales.delete(sale.getSelno());
        assertEquals(
                0,
                db.queryForObject(
                        "SELECT COUNT(*) FROM content_reactions WHERE target_type='SALE' AND target_id=?",
                        Integer.class,
                        sale.getSelno()));

        BoardDto post = new BoardDto();
        post.setCategoryId(6);
        post.setWriter("20268811");
        post.setTitle("게시글 반응 정리");
        post.setContent("본문");
        boards.insert(post);
        BoardCommentDto comment = new BoardCommentDto();
        comment.setPostId(post.getPostId());
        comment.setMemberId(liker.getId());
        comment.setAuthorName(liker.getName());
        comment.setSchoolName(inha.getName());
        comment.setContent("댓글 반응 정리");
        comment = boards.addComment(comment);
        db.update(
                "INSERT INTO content_reactions(member_id,target_type,target_id,kind) VALUES(?,'POST',?,'LIKE')",
                liker.getId(),
                post.getPostId());
        db.update(
                "INSERT INTO content_reactions(member_id,target_type,target_id,kind) VALUES(?,'COMMENT',?,'LIKE')",
                liker.getId(),
                comment.getCommentId());
        boards.delete(post.getPostId());
        assertEquals(
                0,
                db.queryForObject(
                        "SELECT COUNT(*) FROM content_reactions WHERE (target_type='POST' AND target_id=?) OR (target_type='COMMENT' AND target_id=?)",
                        Integer.class,
                        post.getPostId(),
                        comment.getCommentId()));

        Member owner =
                members.save(
                        Member.owner(
                                "shopdelowner",
                                passwords.encode("Pass1234!"),
                                "삭제사장",
                                "shopdelowner@example.com",
                                "010-4444-5555",
                                "888-11-22334"));
        owner.chooseSchool(inha);
        ShopDto shop = new ShopDto();
        shop.setSchoolId(inha.getId());
        shop.setOwnerMemberId(owner.getId());
        shop.setShopname("정리 테스트 가게");
        shop.setStatus("영업중");
        shops.insert(shop);
        owner.linkShop(shop.getShopId());
        members.save(owner);
        db.update(
                "INSERT INTO content_reactions(member_id,target_type,target_id,kind) VALUES(?,'SHOP',?,'LIKE')",
                liker.getId(),
                shop.getShopId());
        shops.delete(shop.getShopId());
        assertEquals(
                0,
                db.queryForObject(
                        "SELECT COUNT(*) FROM content_reactions WHERE target_type='SHOP' AND target_id=?",
                        Integer.class,
                        shop.getShopId()));
        assertNull(members.findById(owner.getId()).orElseThrow().getShopId());
    }

    @Test
    void crossSchoolReviewsBlockedAndFakeImageRejectedWithNosniffOnValidPhoto() throws Exception {
        School inha = schools.findByCampusCode("INHA").orElseThrow();
        School inu = schools.findByCampusCode("INU").orElseThrow();
        Member inhaStudent =
                members.save(
                        Member.student(
                                "20268821",
                                passwords.encode("Pass1234!"),
                                "인하학생",
                                "inha8821@inha.edu",
                                "010-3333-4444",
                                StudentStatus.ENROLLED,
                                inha));
        Member inhaPeer =
                members.save(
                        Member.student(
                                "20268822",
                                passwords.encode("Pass1234!"),
                                "인하동료",
                                "inha8822@inha.edu",
                                "010-3333-4445",
                                StudentStatus.ENROLLED,
                                inha));
        Member inuStudent =
                members.save(
                        Member.student(
                                "20268823",
                                passwords.encode("Pass1234!"),
                                "인천학생",
                                "inu8823@inu.ac.kr",
                                "010-3333-4446",
                                StudentStatus.ENROLLED,
                                inu));
        studentLink.link(inhaStudent);
        studentLink.link(inhaPeer);
        studentLink.link(inuStudent);

        var inhaClient = login("20268822", inha.getId(), "Pass1234!");
        var inuClient = login("20268823", inu.getId(), "Pass1234!");

        var sameSchool =
                inhaClient.send(
                        HttpRequest.newBuilder(url("/api/reviews/user/20268821")).GET().build(),
                        HttpResponse.BodyHandlers.ofString());
        assertEquals(200, sameSchool.statusCode(), sameSchool.body());

        var otherSchool =
                inuClient.send(
                        HttpRequest.newBuilder(url("/api/reviews/user/20268821")).GET().build(),
                        HttpResponse.BodyHandlers.ofString());
        assertEquals(404, otherSchool.statusCode(), otherSchool.body());

        var fakePhoto =
                signupOwnerMultipart(
                        inha.getId(),
                        "fakephotoowner",
                        "888-22-33445",
                        "not-actually-a-png".getBytes(StandardCharsets.UTF_8),
                        "fake.png",
                        "image/png");
        assertEquals(400, fakePhoto.statusCode(), fakePhoto.body());

        var validPhoto =
                signupOwnerMultipart(
                        inha.getId(),
                        "realphotoowner",
                        "888-22-33446",
                        ONE_PIXEL_PNG,
                        "real.png",
                        "image/png");
        assertEquals(201, validPhoto.statusCode(), validPhoto.body());
        String savedPhoto =
                db.queryForObject(
                        "SELECT photo FROM shops WHERE shopname='사진검증가게 realphotoowner'",
                        String.class);
        var fetched =
                HttpClient.newHttpClient()
                        .send(
                                HttpRequest.newBuilder(url("/api/shops/photo/" + savedPhoto))
                                        .GET()
                                        .build(),
                                HttpResponse.BodyHandlers.ofByteArray());
        assertEquals(200, fetched.statusCode());
        assertEquals(
                "nosniff",
                fetched.headers().firstValue("x-content-type-options").orElse(""));
    }

    private URI url(String path) {
        return URI.create("http://127.0.0.1:" + port + path);
    }

    private HttpClient login(String loginId, Long schoolId, String password) throws Exception {
        var client = HttpClient.newBuilder().cookieHandler(new CookieManager()).build();
        var req = HttpRequest.newBuilder(url("/api/members/login"));
        SecurityTestClient.csrf(client, req, "POST", "/api/members/login", port);
        String body =
                "{\"loginId\":\""
                        + loginId
                        + "\",\"schoolId\":"
                        + schoolId
                        + ",\"password\":\""
                        + password
                        + "\"}";
        var res =
                client.send(
                        req.header("Content-Type", "application/json")
                                .POST(HttpRequest.BodyPublishers.ofString(body))
                                .build(),
                        HttpResponse.BodyHandlers.ofString());
        assertEquals(200, res.statusCode(), res.body());
        return client;
    }

    private HttpResponse<String> signupOwnerMultipart(
            Long schoolId,
            String loginId,
            String bizNo,
            byte[] photo,
            String filename,
            String contentType)
            throws Exception {
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("loginId", loginId);
        fields.put("password", "campus1234!");
        fields.put("name", "사진사장");
        fields.put("phone", "010-1234-5678");
        fields.put("email", loginId + "@example.com");
        fields.put("businessNo", bizNo);
        fields.put("schoolId", String.valueOf(schoolId));
        fields.put("shopname", "사진검증가게 " + loginId);
        fields.put("busiKind", "카페");
        fields.put("address", "인천 미추홀구 인하로 100");
        fields.put("latitude", "37.45");
        fields.put("longitude", "126.65");

        String boundary = "phase1-" + UUID.randomUUID();
        var parts = new ArrayList<HttpRequest.BodyPublisher>();
        for (var entry : fields.entrySet()) {
            parts.add(
                    HttpRequest.BodyPublishers.ofString(
                            "--"
                                    + boundary
                                    + "\r\nContent-Disposition: form-data; name=\""
                                    + entry.getKey()
                                    + "\"\r\n\r\n"
                                    + entry.getValue()
                                    + "\r\n",
                            StandardCharsets.UTF_8));
        }
        parts.add(
                HttpRequest.BodyPublishers.ofString(
                        "--"
                                + boundary
                                + "\r\nContent-Disposition: form-data; name=\"photo\"; filename=\""
                                + filename
                                + "\"\r\nContent-Type: "
                                + contentType
                                + "\r\n\r\n"));
        parts.add(HttpRequest.BodyPublishers.ofByteArray(photo));
        parts.add(HttpRequest.BodyPublishers.ofString("\r\n--" + boundary + "--\r\n"));

        var client = HttpClient.newBuilder().cookieHandler(new CookieManager()).build();
        var req = HttpRequest.newBuilder(url("/api/members/signup/owner"));
        SecurityTestClient.csrf(client, req, "POST", "/api/members/signup/owner", port);
        return client.send(
                req.header("Content-Type", "multipart/form-data; boundary=" + boundary)
                        .POST(
                                HttpRequest.BodyPublishers.concat(
                                        parts.toArray(HttpRequest.BodyPublisher[]::new)))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
    }
}
