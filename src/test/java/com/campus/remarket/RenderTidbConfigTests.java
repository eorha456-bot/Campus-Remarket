package com.campus.remarket;

import com.campus.remarket.shared.controller.HealthController;
import com.zaxxer.hikari.HikariDataSource;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mockito;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.PropertiesPropertySource;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.support.PropertiesLoaderUtils;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.util.Map;
import java.util.Properties;

import javax.sql.DataSource;

import static org.junit.jupiter.api.Assertions.*;

/** Render 무료 티어(512MB) + TiDB Cloud Serverless 프로파일과 헬스체크 API를 검증한다. */
class RenderTidbConfigTests {
    @TempDir
    Path storage;

    @Test
    void renderProfileBuildsTidbTlsJdbcUrlFromHostVariables() throws Exception {
        Properties props =
                PropertiesLoaderUtils.loadProperties(
                        new ClassPathResource("application-render.properties"));
        var env = new StandardEnvironment();
        env.getPropertySources()
                .addFirst(
                        new MapPropertySource(
                                "tidb-env",
                                Map.of(
                                        "TIDB_HOST",
                                        "gateway01.ap-southeast-1.prod.aws.tidbcloud.com",
                                        "TIDB_PORT",
                                        "4000",
                                        "TIDB_DATABASE",
                                        "campus_remarket")));
        env.getPropertySources().addLast(new PropertiesPropertySource("render", props));

        String resolvedUrl = env.getProperty("spring.datasource.url");
        assertEquals(
                "jdbc:mysql://gateway01.ap-southeast-1.prod.aws.tidbcloud.com:4000/campus_remarket"
                        + "?sslMode=VERIFY_IDENTITY&enabledTLSProtocols=TLSv1.2,TLSv1.3"
                        + "&createDatabaseIfNotExist=true&connectionTimeZone=%2B09:00"
                        + "&forceConnectionTimeZoneToSession=true&useUnicode=true&characterEncoding=UTF-8",
                resolvedUrl);
        assertEquals("framework", env.getProperty("server.forward-headers-strategy"));
        assertEquals("240000", env.getProperty("spring.datasource.hikari.max-lifetime"));
        assertEquals("120000", env.getProperty("spring.datasource.hikari.idle-timeout"));
        assertEquals("60000", env.getProperty("spring.datasource.hikari.keepalive-time"));
        assertEquals("5", env.getProperty("spring.datasource.hikari.maximum-pool-size"));
        assertEquals("32", env.getProperty("server.tomcat.threads.max"));
    }

    @Test
    void hostedRenderProfileBootsWithTunedPoolAndExposesPublicHealthCheck() throws Exception {
        try (var app =
                new SpringApplicationBuilder(CampusApplication.class)
                        .profiles("hosted", "render")
                        .registerShutdownHook(false)
                        .run(
                                "--server.port=0",
                                "--server.address=127.0.0.1",
                                "--CAMPUS_STORAGE_DIR="
                                        + storage.toAbsolutePath().toString().replace('\\', '/'),
                                "--CAMPUS_DB_URL=jdbc:h2:mem:renderhealth;MODE=MySQL;DB_CLOSE_DELAY=-1",
                                "--CAMPUS_DB_USER=sa",
                                "--CAMPUS_DB_PASSWORD=render-test-only",
                                "--spring.sql.init.data-locations=classpath:reference-data.sql",
                                "--campus.notifications.initial-delay-ms=3600000",
                                "--campus.notifications.enabled=false")) {
            var env = app.getEnvironment();
            assertEquals("framework", env.getProperty("server.forward-headers-strategy"));

            DataSource ds = app.getBean(DataSource.class);
            assertInstanceOf(HikariDataSource.class, ds);
            HikariDataSource hikari = (HikariDataSource) ds;
            assertEquals(5, hikari.getMaximumPoolSize());
            assertEquals(0, hikari.getMinimumIdle());
            assertEquals(240_000L, hikari.getMaxLifetime());
            assertEquals(120_000L, hikari.getIdleTimeout());
            assertEquals(60_000L, hikari.getKeepaliveTime());

            int port = Integer.parseInt(env.getProperty("local.server.port"));
            HttpResponse<String> res =
                    HttpClient.newHttpClient()
                            .send(
                                    HttpRequest.newBuilder(
                                                    URI.create(
                                                            "http://127.0.0.1:"
                                                                    + port
                                                                    + "/api/health"))
                                            .GET()
                                            .build(),
                                    HttpResponse.BodyHandlers.ofString());
            assertEquals(200, res.statusCode());
            assertTrue(res.body().contains("\"status\":\"UP\""));
            assertTrue(res.body().contains("\"database\":\"UP\""));
        }
    }

    @Test
    void healthEndpointReturns503WithoutLeakingInternalErrorsWhenDatabaseIsDown() {
        JdbcTemplate failingDb = Mockito.mock(JdbcTemplate.class);
        Mockito.when(failingDb.queryForObject("SELECT 1", Integer.class))
                .thenThrow(new DataAccessResourceFailureException("secret-tidb-host:4000 refused"));

        var response = new HealthController(failingDb).health();
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, response.getStatusCode());
        assertEquals(Map.of("status", "DOWN", "database", "DOWN"), response.getBody());
    }
}
