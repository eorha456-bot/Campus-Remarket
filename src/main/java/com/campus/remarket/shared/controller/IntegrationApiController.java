package com.campus.remarket.shared.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 브라우저 지도 연동에 필요한 공개 설정 API. 서버 비밀 키를 포함하지 않는 지도 클라이언트 키를 반환한다.
 *
 * <p>HTTP 요청을 해석하는 경계이며, 응답 형식과 세션·권한 검증을 확인하는 곳이다.
 */
@RestController
public class IntegrationApiController {
    private final String mapsKey;

    public IntegrationApiController(@Value("${integrations.google-maps-key:}") String mapsKey) {
        this.mapsKey = mapsKey;
    }

    @GetMapping("/api/integrations/config")
    public Map<String, String> config() {
        return Map.of("mapsKey", mapsKey);
    }
}
