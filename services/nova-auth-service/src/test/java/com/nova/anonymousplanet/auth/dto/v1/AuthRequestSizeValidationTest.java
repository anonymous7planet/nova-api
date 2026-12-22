package com.nova.anonymousplanet.auth.dto.v1;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/** 로그인·토큰 요청 DTO 의 길이 제한(@Size) */
class AuthRequestSizeValidationTest {

    private static final ValidatorFactory FACTORY = Validation.buildDefaultValidatorFactory();
    private static final Validator VALIDATOR = FACTORY.getValidator();

    @AfterAll
    static void close() {
        FACTORY.close();
    }

    private static Set<String> invalidFields(Object request) {
        Set<ConstraintViolation<Object>> violations = VALIDATOR.validate(request);
        return violations.stream().map(v -> v.getPropertyPath().toString()).collect(Collectors.toSet());
    }

    @Test
    @DisplayName("로그인 비밀번호는 72자까지 받는다 (BCrypt 는 72바이트까지만 처리)")
    void loginPassword() {
        assertThat(invalidFields(new UserAuthDto.LoginRequest("user@example.com", "a".repeat(72), null))).isEmpty();
        assertThat(invalidFields(new UserAuthDto.LoginRequest("user@example.com", "a".repeat(73), null))).containsExactly("password");
    }

    @Test
    @DisplayName("로그인 이메일은 254자를 넘으면 안 된다")
    void loginEmail() {
        String tooLong = "a".repeat(64) + "@" + "b".repeat(63) + "." + "c".repeat(63) + "." + "d".repeat(62);
        assertThat(tooLong).hasSize(255);
        assertThat(invalidFields(new UserAuthDto.LoginRequest(tooLong, "Password1!", null))).contains("email");
    }

    @Test
    @DisplayName("refreshToken 은 2048자까지 받는다 (재발급·로그아웃)")
    void refreshToken() {
        assertThat(invalidFields(new TokenDto.ReIssueRequest("t".repeat(2048)))).isEmpty();
        assertThat(invalidFields(new TokenDto.ReIssueRequest("t".repeat(2049)))).containsExactly("refreshToken");
        assertThat(invalidFields(new TokenDto.LogoutRequest("t".repeat(2049)))).containsExactly("refreshToken");
    }
}
