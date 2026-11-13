package com.campus.remarket.member.dao;

import com.campus.remarket.member.model.EmailVerification;

import java.util.Optional;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 이메일 인증 MyBatis 저장소. 인증 성공·실패 횟수도 자동 감지 없이 명시적으로 저장한다.
 */
@Mapper
public interface EmailVerificationDao {
    Optional<EmailVerification> findTopByEmailOrderByIdDesc(@Param("email") String email);

    int deleteByEmail(@Param("email") String email);

    int insert(EmailVerification verification);

    int update(EmailVerification verification);

    default EmailVerification save(EmailVerification verification) {
        if (verification.getId() == null) insert(verification);
        else update(verification);
        return verification;
    }
}
