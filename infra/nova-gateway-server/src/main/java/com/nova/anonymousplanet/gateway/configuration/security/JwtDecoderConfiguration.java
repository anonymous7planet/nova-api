package com.nova.anonymousplanet.gateway.configuration.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusReactiveJwtDecoder;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;

import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.gateway.configuration.security
 * fileName : JwtDecoderConfiguration
 * description : access 토큰의 서명·형식·만료를 검증하는 Spring Security 디코더.
 *
 * gateway는 토큰을 만들지 않고 검증만 하므로 다음 설정은 필요 없다.
 * - 토큰 유효 시간: 만료 시각(exp)이 토큰 안에 들어 있어 검증할 때 자동으로 확인된다.
 * - refresh 토큰 시크릿: refresh 토큰은 auth 서비스(재발급)에서만 검증한다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-15      Jinhong Min      최초 생성 (jjwt 기반 JwtTokenProvider 대체)
 * ==============================================
 */
@Configuration
public class JwtDecoderConfiguration {
    // HS256 은 32바이트(256비트) 이상의 키가 필요하다
    private static final int MIN_SECRET_BYTES = 32;

    @Bean
    public ReactiveJwtDecoder reactiveJwtDecoder(@Value("${nova.auth.jwt.access-token.secret}") String accessSecretKey) {
        byte[] key = accessSecretKey.getBytes(StandardCharsets.UTF_8);
        if (key.length < MIN_SECRET_BYTES) {
            // 첫 요청 때가 아니라 시작 때 실패하게 한다
            throw new IllegalStateException("nova.auth.jwt.access-token.secret 값은 " + MIN_SECRET_BYTES + "바이트 이상이어야 합니다.");
        }
        NimbusReactiveJwtDecoder decoder = NimbusReactiveJwtDecoder
                .withSecretKey(new SecretKeySpec(key, "HmacSHA256"))
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
        // Spring 기본값은 만료 후 60초까지 허용한다. 설정한 유효 시간을 그대로 지키도록 0초로 둔다
        decoder.setJwtValidator(JwtValidators.createDefaultWithValidators(List.of(new JwtTimestampValidator(Duration.ZERO))));
        return decoder;
    }
}
