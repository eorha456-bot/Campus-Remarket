package com.campus.remarket.auth;

import com.campus.remarket.member.model.Member;

import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;

import java.io.Serial;
import java.util.List;

/**
 * Spring Security에 저장할 로그인 사용자 정보. 회원 ID·역할과 인증에 필요한 자격 정보를 제공한다.
 */
public final class CampusPrincipal extends User {
    @Serial
    private static final long serialVersionUID = 1L;
    private final long memberId;

    public CampusPrincipal(long memberId, String accountKey, String encodedPassword, String role) {
        super(accountKey, encodedPassword, List.of(new SimpleGrantedAuthority("ROLE_" + role)));
        this.memberId = memberId;
    }

    public long memberId() {
        return memberId;
    }

    /**
     * Refresh authorization from a live member row without copying its password hash.
     */
    public static CampusPrincipal forSession(Member account) {
        var principal =
                new CampusPrincipal(
                        account.getId(), account.getAccountKey(), "", account.getRole().name());
        principal.eraseCredentials();
        return principal;
    }
}
