package com.nova.anonymousplanet.auth.messaging;

import com.nova.anonymousplanet.messaging.schema.email.template.EmailTemplate;
import lombok.Getter;

import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.messaging
 * fileName : AuthEmail
 * author : Jinhong Min
 * date : 2026-12-23
 * description : 공통 인증이 보내는 메일. 기본 템플릿은 nova-notification-service 의 templates/email/auth 에 있다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-23      Jinhong Min      최초 생성
 * ==============================================
 */
@Getter
public enum AuthEmail implements EmailTemplate {

    PASSWORD_RESET_CODE("auth/password-reset-code", "비밀번호 찾기 인증번호", "code", "expireMinutes"),
    SIGNUP_APPROVED("auth/signup-approved", "가입 승인 안내"),
    SIGNUP_REJECTED("auth/signup-rejected", "가입 반려 안내", "reason"),
    PASSWORD_RESET_BY_ADMIN("auth/password-reset-by-admin", "비밀번호 초기화 안내"),
    ;

    private final String path;
    private final String description;
    private final List<String> requiredVariables;

    AuthEmail(String path, String description, String... requiredVariables) {
        this.path = path;
        this.description = description;
        this.requiredVariables = List.of(requiredVariables);
    }
}
