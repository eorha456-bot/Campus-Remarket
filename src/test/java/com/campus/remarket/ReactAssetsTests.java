package com.campus.remarket;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import static org.junit.jupiter.api.Assertions.*;

/** React 빌드 결과가 Spring 서버에서 실제로 제공되는지 검사합니다. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=jdbc:h2:mem:reactassets;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "campus.notifications.initial-delay-ms=3600000"})
class ReactAssetsTests {
    @LocalServerPort
    int port;

    final HttpClient browser = HttpClient.newHttpClient();

    HttpResponse<String> get(String path) throws Exception {
        return browser.send(
                HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path)).GET().build(),
                HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void anonymousVisitorCanLoadReactHtmlAndItsBuiltAssets() throws Exception {
        var page = get("/react/index.html");
        assertEquals(200, page.statusCode());
        assertTrue(page.headers().firstValue("Content-Type").orElse("").contains("text/html"));
        assertTrue(page.body().contains("id=\"root\""));

        var scripts = Pattern.compile("src=\"(/react/assets/[^\"]+\\.js)\"").matcher(page.body());
        assertTrue(scripts.find(), "HTML에 배포용 React JavaScript 경로가 있어야 합니다.");
        var javascript = get(scripts.group(1));
        assertEquals(200, javascript.statusCode());
        assertTrue(javascript.headers().firstValue("Content-Type").orElse("").contains("javascript"));
        assertFalse(javascript.body().isBlank());

        var styles = Pattern.compile("href=\"(/react/assets/[^\"]+\\.css)\"").matcher(page.body());
        assertTrue(styles.find(), "HTML에 배포용 CSS 경로가 있어야 합니다.");
        var css = get(styles.group(1));
        assertEquals(200, css.statusCode());
        assertTrue(css.headers().firstValue("Content-Type").orElse("").contains("text/css"));
    }

    @Test
    void existingProductApiRemainsAvailableAlongsideReact() throws Exception {
        var response = get("/api/products");
        assertEquals(200, response.statusCode());
        assertTrue(response.headers().firstValue("Content-Type").orElse("").contains("application/json"));
        assertTrue(response.body().startsWith("["));
    }

    @Test
    void rootRedirectsToUnifiedReactAppAndLegacyRoutesStayCompatible() throws Exception {
        var root = get("/");
        assertEquals(302, root.statusCode());
        var location = root.headers().firstValue("Location").orElse("");
        assertTrue(location.endsWith("/react/index.html#/"), "예상 리다이렉트 경로가 아닙니다: " + location);

        var legacyStudent = get("/sales/selectAll");
        assertEquals(200, legacyStudent.statusCode());
    }
}
