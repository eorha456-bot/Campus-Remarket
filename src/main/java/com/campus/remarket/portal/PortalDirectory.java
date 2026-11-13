package com.campus.remarket.portal;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Properties;

/**
 * 운영 센터에 필요한 회원·학교·담당자 조회를 모은 디렉터리. 화면용 회원 정보와 선택 목록을 구성한다.
 */
@RestController
public class PortalDirectory {
    private final Path file;

    public PortalDirectory(
            @Value("${campus.portal.links-file:config/portal-links.properties}") String path) {
        file = Path.of(path);
    }

    @GetMapping("/api/portals")
    public Map<String, String> links() {
        var values = new Properties();
        if (Files.isRegularFile(file))
            try (var input = Files.newInputStream(file)) {
                values.load(input);
            } catch (IOException ignored) {
            }
        return Map.of(
                "student",
                values.getProperty("student", "/"),
                "owner",
                values.getProperty("owner", "/owner/"),
                "admin",
                values.getProperty("admin", "/admin/"));
    }
}
