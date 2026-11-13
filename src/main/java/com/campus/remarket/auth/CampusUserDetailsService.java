package com.campus.remarket.auth;

import com.campus.remarket.member.dao.MemberDao;

import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

/**
 * Spring Security의 계정 조회 어댑터. MemberDao의 회원을 인증용 CampusPrincipal로 변환한다.
 */
@Service
public class CampusUserDetailsService implements UserDetailsService {
    private final MemberDao members;

    public CampusUserDetailsService(MemberDao members) {
        this.members = members;
    }

    @Override
    public CampusPrincipal loadUserByUsername(String accountKey) throws UsernameNotFoundException {
        var account =
                members.findByAccountKey(accountKey)
                        .orElseThrow(() -> new UsernameNotFoundException("회원 계정을 찾을 수 없습니다."));
        return new CampusPrincipal(
                account.getId(),
                account.getAccountKey(),
                account.getPassword(),
                account.getRole().name());
    }
}
