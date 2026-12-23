package com.nova.anonymousplanet.auth.member.configuration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.configuration
 * fileName : MemberSignupProperties
 * author : Jinhong Min
 * date : 2026-12-23
 * description : 회원가입 설정 (nova.auth.signup.*)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-23      Jinhong Min      최초 생성
 * ==============================================
 */
@ConfigurationProperties(prefix = "nova.auth.signup")
public record MemberSignupProperties(
        /* 이메일 인증을 마쳐야 가입할 수 있는지. 프론트가 인증 화면을 붙인 뒤에 켠다 */
        @DefaultValue("false") boolean emailVerificationRequired
) {
}
