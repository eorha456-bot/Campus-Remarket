package com.campus.remarket.member.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * 비밀번호 해시 정책을 등록한다. 회원 가입·로그인·비밀번호 변경이 동일한 PasswordEncoder를 사용하게 한다.
 */
@Configuration
public class PasswordConfig {
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(); // 같은 비밀번호도 매번 다른 값으로 저장되고, 되돌릴 수 없는 방식
    }
}
