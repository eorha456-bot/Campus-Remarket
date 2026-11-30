package com.campus.remarket.config;


import com.campus.remarket.auth.CampusPrincipal;

import com.campus.remarket.member.dao.MemberDao;
import com.campus.remarket.member.util.LoginSession;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * URL별 접근 권한·로그인 세션·CSRF 검증 정책을 등록한다. 공개 조회와 인증이 필요한 변경 요청을 구분한다.
 */
@Configuration
public class LoginSecurityConfig {
    @Bean
    HttpSessionSecurityContextRepository memberSecurityContexts() {
        return new HttpSessionSecurityContextRepository();
    }

    @Bean
    HttpSessionCsrfTokenRepository accountCsrfRepository() {
        var repository = new HttpSessionCsrfTokenRepository();
        repository.setHeaderName("X-Account-CSRF");
        return repository;
    }

    @Bean
    SecurityFilterChain campusSecurity(
            HttpSecurity http,
            MemberDao members,
            HttpSessionCsrfTokenRepository csrf,
            HttpSessionSecurityContextRepository contexts)
            throws Exception {
        RequestMatcher allMutations =
                request -> {
                    if (List.of("GET", "HEAD", "OPTIONS", "TRACE").contains(request.getMethod())) {
                        return false;
                    }
                    String path = request.getServletPath();
                    if (path.startsWith("/api/members/") || path.startsWith("/api/account/")) {
                        return true;
                    }
                    var session = request.getSession(false);
                    return session != null && LoginSession.memberId(session) != null;
                };
        var unifiedCsrf =
                new CsrfTokenRequestAttributeHandler() {
                    @Override
                    public String resolveCsrfTokenValue(
                            HttpServletRequest request, CsrfToken csrfToken) {
                        String value = request.getHeader(csrfToken.getHeaderName());
                        if (StringUtils.hasText(value)) return value;
                        value = request.getHeader("X-CSRF-Token");
                        if (StringUtils.hasText(value)) return value;
                        value = super.resolveCsrfTokenValue(request, csrfToken);
                        if (StringUtils.hasText(value)) return value;
                        value = request.getParameter("csrfToken");
                        if (StringUtils.hasText(value)) return value;
                        return request.getParameter("csrf");
                    }
                };
        http.csrf(
                        config ->
                                config.csrfTokenRepository(csrf)
                                        .csrfTokenRequestHandler(unifiedCsrf)
                                        .requireCsrfProtectionMatcher(allMutations))
                .securityContext(
                        config ->
                                config.securityContextRepository(contexts)
                                        .requireExplicitSave(true))
                .requestCache(config -> config.disable())
                .formLogin(config -> config.disable())
                .httpBasic(config -> config.disable())
                .logout(config -> config.disable())
                .authorizeHttpRequests(
                        config ->
                                config.requestMatchers("/api/admin/**", "/api/members/admin/**")
                                        .hasRole("ADMIN")
                                        .requestMatchers("/api/owner/**")
                                        .hasAnyRole("OWNER", "MANAGER")
                                        .requestMatchers(
                                                "/api/members/managers", "/api/members/managers/**")
                                        .hasRole("OWNER")
                                        .requestMatchers("/api/members/me", "/api/account/password")
                                        .authenticated()
                                        .anyRequest()
                                        .permitAll())
                .exceptionHandling(
                        config ->
                                config.authenticationEntryPoint(
                                                (request, response, error) ->
                                                        jsonError(response, 401, "로그인이 필요해요."))
                                        .accessDeniedHandler(
                                                (request, response, error) ->
                                                        jsonError(
                                                                response,
                                                                403,
                                                                "권한 또는 인증 정보가 올바르지 않습니다. 화면을 새로고침해"
                                                                        + " 주세요.")))
                .headers(config -> config.frameOptions(frame -> frame.sameOrigin()))
                .addFilterBefore(
                        new MemberSessionAuthentication(members, contexts),
                        AnonymousAuthenticationFilter.class);
        return http.build();
    }

    private static void jsonError(HttpServletResponse response, int status, String message)
            throws IOException {
        response.setStatus(status);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"message\":\"" + message + "\"}");
    }

    /**
     * Resolve the current DB role on every request, including deleted managers and revoked
     * passwords.
     */
    private static final class MemberSessionAuthentication extends OncePerRequestFilter {
        private final MemberDao members;
        private final HttpSessionSecurityContextRepository contexts;

        MemberSessionAuthentication(
                MemberDao members, HttpSessionSecurityContextRepository contexts) {
            this.members = members;
            this.contexts = contexts;
        }

        @Override
        protected void doFilterInternal(
                HttpServletRequest request, HttpServletResponse response, FilterChain chain)
                throws ServletException, IOException {
            var session = request.getSession(false);
            var authentication = SecurityContextHolder.getContext().getAuthentication();
            if (session != null
                    && (LoginSession.memberId(session) != null || authentication != null)) {
                var id = LoginSession.memberId(session);
                var principal =
                        authentication != null
                                && authentication.isAuthenticated()
                                && authentication.getPrincipal()
                                instanceof CampusPrincipal user
                                ? user
                                : null;
                var member =
                        id != null && principal != null && id.longValue() == principal.memberId()
                                ? members.findById(id).orElse(null)
                                : null;
                if (member == null
                        || member.isWithdrawn()
                        || !member.getAccountKey().equals(principal.getUsername())
                        || credentialsRevoked(session, member)) {
                    SecurityContextHolder.clearContext();
                    session.invalidate();
                } else if (authentication.getAuthorities().stream()
                        .noneMatch(
                                a -> a.getAuthority().equals("ROLE_" + member.getRole().name()))) {
                    var current = CampusPrincipal.forSession(member);
                    var context = SecurityContextHolder.createEmptyContext();
                    context.setAuthentication(
                            UsernamePasswordAuthenticationToken.authenticated(
                                    current, null, current.getAuthorities()));
                    SecurityContextHolder.setContext(context);
                    contexts.saveContext(context, request, response);
                }
            }
            chain.doFilter(request, response);
        }

        private static boolean credentialsRevoked(
                jakarta.servlet.http.HttpSession session,
                com.campus.remarket.member.model.Member member) {
            long current = member.getCredentialsVersion();
            if (session.getAttribute("credentialVersion") instanceof Long version) {
                return version.longValue() != current;
            }
            return current > 0;
        }
    }
}
