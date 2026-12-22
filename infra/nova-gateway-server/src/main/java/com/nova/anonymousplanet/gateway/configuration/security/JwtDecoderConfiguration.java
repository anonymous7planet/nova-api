package com.nova.anonymousplanet.gateway.configuration.security;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwtAudienceValidator;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusReactiveJwtDecoder;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;

import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.X509EncodedKeySpec;
import java.time.Duration;
import java.util.Base64;
import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.gateway.configuration.security
 * fileName : JwtDecoderConfiguration
 * author : Jinhong Min
 * date : 2026-12-15
 * description : access 토큰의 서명·형식·만료·발급자(iss)·대상(aud)을 검증하는 Spring Security 디코더.
 *
 * gateway는 공개키만 가지므로 토큰을 확인할 수만 있고 만들 수는 없다. 다음 설정도 필요 없다.
 * - 토큰 유효 시간: 만료 시각(exp)이 토큰 안에 들어 있어 검증할 때 자동으로 확인된다.
 * - refresh 토큰 시크릿: refresh 토큰은 auth 서비스(재발급)에서만 검증한다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-15      Jinhong Min      최초 생성 (jjwt 기반 JwtTokenProvider 대체)
 * 2026-12-15      Jinhong Min      비밀키(HS256) 대신 공개키(RS256)로 검증, iss·aud 확인 추가
 * ==============================================
 */
@Slf4j
@Configuration
public class JwtDecoderConfiguration {
    private static final String PUBLIC_KEY_PROPERTY = "nova.auth.jwt.access-token.public-key";
    private static final int MIN_RSA_BITS = 2048;

    @Bean
    public ReactiveJwtDecoder reactiveJwtDecoder(
            @Value("${" + PUBLIC_KEY_PROPERTY + "}") String accessPublicKey,
            @Value("${nova.auth.jwt.issuer}") String issuer,
            @Value("${nova.auth.jwt.audience}") String audience
    ) {
        NimbusReactiveJwtDecoder decoder = NimbusReactiveJwtDecoder
                .withPublicKey(toPublicKey(accessPublicKey))
                .signatureAlgorithm(SignatureAlgorithm.RS256)
                .build();
        decoder.setJwtValidator(JwtValidators.createDefaultWithValidators(List.of(
                // Spring 기본값은 만료 후 60초까지 허용한다. 설정한 유효 시간을 그대로 지키도록 0초로 둔다
                new JwtTimestampValidator(Duration.ZERO),
                new JwtIssuerValidator(issuer),       // 우리 auth 서비스가 만든 토큰인지
                new JwtAudienceValidator(audience)))); // 우리 API 에 쓰라고 만든 토큰인지
        return decoder;
    }

    /**
     * 설정 값(X.509) → RSA 공개키. PEM 전체를 넣어도 되고, 머리말·줄바꿈을 뺀 한 줄(Base64)을 넣어도 된다.
     * 값이 잘못되면 첫 요청 때가 아니라 시작할 때 실패하게 한다.
     */
    private static RSAPublicKey toPublicKey(String value) {
        try {
            byte[] der = Base64.getDecoder().decode(value.replaceAll("-----[A-Z ]+-----|\\s", ""));
            RSAPublicKey key = (RSAPublicKey) KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(der));
            if (key.getModulus().bitLength() >= MIN_RSA_BITS) {
                return key;
            }
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            log.error("{} 값을 RSA 공개키로 읽을 수 없습니다: {}", PUBLIC_KEY_PROPERTY, e.getClass().getSimpleName());
        }
        throw new IllegalStateException(PUBLIC_KEY_PROPERTY + " 값은 " + MIN_RSA_BITS + "비트 이상의 RSA 공개키여야 합니다.");
    }
}
