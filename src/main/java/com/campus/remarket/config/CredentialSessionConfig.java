package com.campus.remarket.config;

import com.campus.remarket.member.service.AccountService;

import jakarta.servlet.http.*;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.*;

/**
 * 비밀번호 변경 뒤 이전 인증 세션을 무효화하는 필터를 등록한다. 세션 발급 시각과 계정의 폐기 시각을 비교한다.
 */
@Configuration
public class CredentialSessionConfig implements WebMvcConfigurer {
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(
                        new HandlerInterceptor() {
                            public boolean preHandle(
                                    HttpServletRequest r,
                                    HttpServletResponse response,
                                    Object handler) {
                                var s = r.getSession(false);
                                if (s != null
                                        && s.getAttribute("loginMemberId") instanceof Long id) {
                                    long changed = AccountService.REVOKED.getOrDefault(id, 0L);
                                    Object started = s.getAttribute("credentialStart");
                                    if (changed > 0
                                            && (!(started instanceof Long n) || n < changed))
                                        s.invalidate();
                                }
                                return true;
                            }
                        })
                .addPathPatterns("/api/**");
    }
}
