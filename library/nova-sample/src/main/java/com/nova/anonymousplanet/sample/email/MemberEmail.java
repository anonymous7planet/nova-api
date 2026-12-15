package com.nova.anonymousplanet.sample.email;

import com.nova.anonymousplanet.messaging.schema.email.template.EmailTemplate;
import lombok.Getter;

import java.util.List;

/**
 * 회원 메일
 */
@Getter
public enum MemberEmail implements EmailTemplate {

    WELCOME("member/welcome", "회원가입 축하", "email"),
    VERIFY_CODE("member/verify-code", "인증번호", "code"),
    PASSWORD_RESET("member/password-reset", "비밀번호 재설정", "resetUrl"),
    WITHDRAW("member/withdraw", "회원 탈퇴 안내"),

    ;

    private final String path;
    private final String description;
    private final List<String> requiredVariables;

    MemberEmail(String path, String description, String... requiredVariables) {
        this.path = path;
        this.description = description;
        this.requiredVariables = List.of(requiredVariables);
    }
}
