package com.nova.anonymousplanet.gateway.configuration.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.gateway.configuration.properties
 * fileName : NovaGatewayRateLimitProperties
 * author : Jinhong Min
 * date : 2026-12-15
 * description :
 * 요청 수 제한 설정 (nova.gateway.rate-limit.*). 값을 바꾸면 게이트웨이를 다시 시작해야 적용된다.
 * - auth: 로그인·가입·비밀번호 찾기처럼 비밀번호 대입·대량 가입을 막아야 하는 경로. IP마다 센다.
 * - api : 그 밖의 모든 요청. 로그인한 요청은 사용자마다, 아니면 IP마다 센다.
 * - "seconds 초에 requests 번"까지 허용한다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-15      Jinhong Min      최초 생성
 * 2026-12-23      Jinhong Min      비밀번호 찾기·가입 이메일 인증 경로 추가
 * ==============================================
 */
@ConfigurationProperties(prefix = "nova.gateway.rate-limit")
public record NovaGatewayRateLimitProperties(
        @DefaultValue("true") boolean enabled,
        @DefaultValue Auth auth,
        @DefaultValue Api api
) {

    /**
     * @param paths 게이트웨이가 받은 원래 경로 기준 패턴 (예: /api/auth/v1/login)
     */
    public record Auth(
            @DefaultValue({"/api/auth/v1/login", "/api/auth/v1/login/admin", "/api/auth/v1/login/admin/password", "/api/auth/v1/signup",
                    "/api/auth/v1/password/reset", "/api/auth/v1/password/reset/code",
                    "/api/auth/v1/signup/email/code", "/api/auth/v1/signup/email/verify"}) List<String> paths,
            @DefaultValue("10") int requests,
            @DefaultValue("60") int seconds
    ) {
        public Auth {
            paths = List.copyOf(paths);
            requirePositive("auth", requests, seconds);
        }
    }

    public record Api(
            @DefaultValue("20") int requests,
            @DefaultValue("1") int seconds
    ) {
        public Api {
            requirePositive("api", requests, seconds);
        }
    }

    private static void requirePositive(String name, int requests, int seconds) {
        if (requests < 1 || seconds < 1) {
            throw new IllegalArgumentException(
                    "nova.gateway.rate-limit." + name + " 의 requests 와 seconds 는 1 이상이어야 합니다. 끄려면 enabled: false 를 쓰세요.");
        }
    }
}
