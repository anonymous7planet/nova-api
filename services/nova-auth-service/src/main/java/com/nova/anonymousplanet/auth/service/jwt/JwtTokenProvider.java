package com.nova.anonymousplanet.auth.service.jwt;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import com.nova.anonymousplanet.auth.dto.v1.TokenDto;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.JwtValidationException;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;


/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.infrastructure.jwt
 * fileName : JwtTokenProvider
 * author : Jinhong Min
 * date : 2025-04-21
 * description : JWT 토큰(Access/Refresh)의 생성, 검증 및 클레임 추출 기능을 담당하는 유틸리티 클래스.
 *               인증 서버에서 JWT 기반 인증 로직 구현 시 핵심적인 역할을 하며, 보안 키를 기반으로 서명된 토큰을 발급하고
 *               클라이언트로부터 전달받은 토큰의 유효성을 확인하고 필요한 정보를 추출하는 역할을 수행함.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2025-04-21         Jinhong Min         최초 생성
 * 2026-12-08      Jinhong Min      refresh 토큰 서명 키를 refresh 키로 수정, 파싱 실패 로그에서 토큰 원문 제거
 * 2026-12-09      Jinhong Min      만료 시간을 Duration으로 변경 (밀리초 설정값을 초로 보고 1000배 길어지던 문제 수정)
 * 2026-12-15      Jinhong Min      jjwt 대신 Spring Security JwtEncoder·JwtDecoder 사용 (토큰 형식은 그대로)
 * ==============================================
 */
@Slf4j
@Component
public class JwtTokenProvider {
    // HS256 은 32바이트(256비트) 이상의 키가 필요하다
    private static final int MIN_SECRET_BYTES = 32;
    private static final JwsHeader HS256_HEADER = JwsHeader.with(MacAlgorithm.HS256).build();

    // 설정값이 숫자만 있으면 밀리초로 해석된다. (예: 900000 = 15분, "15m"/"14d" 형식도 가능)
    private final Duration accessTokenExpiration;
    private final Duration refreshTokenExpiration;
    // access 토큰과 refresh 토큰은 서로 다른 키를 쓴다
    private final JwtEncoder accessTokenEncoder;
    private final JwtEncoder refreshTokenEncoder;
    private final JwtDecoder accessTokenDecoder;
    private final JwtDecoder refreshTokenDecoder;

    public JwtTokenProvider(
            @Value("${nova.auth.jwt.access-token.secret}") String accessSecretKey,
            @Value("${nova.auth.jwt.refresh-token.secret}") String refreshSecretKey,
            @Value("${nova.auth.jwt.access-token.expiration}") Duration accessTokenExpiration,
            @Value("${nova.auth.jwt.refresh-token.expiration}") Duration refreshTokenExpiration
    ) {
        this.accessTokenExpiration = accessTokenExpiration;
        this.refreshTokenExpiration = refreshTokenExpiration;

        SecretKey accessKey = toSecretKey(accessSecretKey, "nova.auth.jwt.access-token.secret");
        SecretKey refreshKey = toSecretKey(refreshSecretKey, "nova.auth.jwt.refresh-token.secret");
        this.accessTokenEncoder = new NimbusJwtEncoder(new ImmutableSecret<>(accessKey));
        this.refreshTokenEncoder = new NimbusJwtEncoder(new ImmutableSecret<>(refreshKey));
        this.accessTokenDecoder = createDecoder(accessKey);
        this.refreshTokenDecoder = createDecoder(refreshKey);
    }

    /**
     * Access Token을 생성합니다.
     * userUuid와 Role, deviceId를 저장
     */
    public String createAccessToken(TokenDto.IssueRequest reqDto) {
        JwtClaimsSet claims = baseClaims(reqDto, accessTokenExpiration)
                .claim("role", reqDto.role().getCode())
                .build();
        return encode(accessTokenEncoder, claims);
    }

    /**
     * Refresh Token을 생성합니다.
     * userUuid와 deviceId를 저장
     */
    public String createRefreshToken(TokenDto.IssueRequest reqDto) {
        return encode(refreshTokenEncoder, baseClaims(reqDto, refreshTokenExpiration).build());
    }

    /**
     * AccessToken의 유효성(서명·형식·만료)을 검증합니다.
     */
    public boolean validateAccessToken(String token) {
        return validateToken(token, accessTokenDecoder, "accessToken");
    }

    /**
     * RefreshToken의 유효성(서명·형식·만료)을 검증합니다.
     */
    public boolean validateRefreshToken(String token) {
        return validateToken(token, refreshTokenDecoder, "refreshToken");
    }

    /**
     * Access Token을 검증하고 클레임이 담긴 Jwt를 반환합니다. 검증에 실패하면 JwtException
     */
    public Jwt getAccessTokenClaims(String token) {
        return accessTokenDecoder.decode(token);
    }

    /**
     * Refresh Token을 검증하고 클레임이 담긴 Jwt를 반환합니다. 검증에 실패하면 JwtException
     */
    public Jwt getRefreshTokenClaims(String token) {
        return refreshTokenDecoder.decode(token);
    }

    private static JwtClaimsSet.Builder baseClaims(TokenDto.IssueRequest reqDto, Duration expiration) {
        Instant now = Instant.now();
        return JwtClaimsSet.builder()
                .subject(reqDto.userUuid())
                .issuedAt(now)
                .expiresAt(now.plus(expiration))
                .claim("deviceId", reqDto.deviceId());
    }

    private static String encode(JwtEncoder encoder, JwtClaimsSet claims) {
        return encoder.encode(JwtEncoderParameters.from(HS256_HEADER, claims)).getTokenValue();
    }

    private static boolean validateToken(String token, JwtDecoder decoder, String tokenType) {
        try {
            decoder.decode(token);
            return true;
        } catch (JwtValidationException e) {
            log.error("{} 검증 실패: 만료 등 유효하지 않은 토큰", tokenType);
        } catch (JwtException | IllegalArgumentException e) {
            log.error("{} 검증 실패: 서명 또는 형식 오류", tokenType); // 토큰 원문은 로그에 남기지 않는다
        }
        return false;
    }

    private static JwtDecoder createDecoder(SecretKey key) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
        // Spring 기본값은 만료 후 60초까지 허용한다. 설정한 유효 시간을 그대로 지키도록 0초로 둔다
        decoder.setJwtValidator(JwtValidators.createDefaultWithValidators(List.of(new JwtTimestampValidator(Duration.ZERO))));
        return decoder;
    }

    /** 키가 짧으면 첫 로그인 때가 아니라 서비스 시작 때 실패하게 한다 */
    private static SecretKey toSecretKey(String secret, String propertyName) {
        byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < MIN_SECRET_BYTES) {
            throw new IllegalStateException(propertyName + " 값은 " + MIN_SECRET_BYTES + "바이트 이상이어야 합니다.");
        }
        return new SecretKeySpec(bytes, "HmacSHA256");
    }
}
