package com.nova.anonymousplanet.auth.configuration.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.configuration.properties
 * fileName : InitialAdminProperties
 * author : Jinhong Min
 * date : 2026-12-22
 * description : 첫 관리자 계정 (nova.auth.initial-admin.*). 환경 변수 NOVA_ADMIN_LOGIN_ID·NOVA_ADMIN_PASSWORD 로만 넣는다 (기본값 없음)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-22      Jinhong Min      최초 생성
 * ==============================================
 */
@ConfigurationProperties(prefix = "nova.auth.initial-admin")
public record InitialAdminProperties(
        /* 관리자 로그인 아이디. 비우면 아무것도 하지 않는다 */
        String loginId,
        /* 관리자 비밀번호 (가입과 같은 규칙). 처음 만들 때만 쓴다. 로그에 남기지 않는다 */
        String password
) {
    /** 아이디만 있어도 된다 (이미 있는 관리자에게 아이디를 붙일 때는 비밀번호가 필요 없다) */
    public boolean isConfigured() {
        return loginId != null && !loginId.isBlank();
    }

    /** 비밀번호가 로그·예외 메시지에 찍히지 않게 한다 */
    @Override
    public String toString() {
        return "InitialAdminProperties[loginId=" + loginId + ", password=" + (password == null ? "null" : "****") + "]";
    }
}
