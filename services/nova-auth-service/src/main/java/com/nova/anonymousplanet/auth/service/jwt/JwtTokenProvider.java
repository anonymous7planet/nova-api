package com.nova.anonymousplanet.auth.service.jwt;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import com.nova.anonymousplanet.auth.dto.v1.TokenDto;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtAudienceValidator;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.JwtValidationException;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.interfaces.RSAPrivateCrtKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.RSAPublicKeySpec;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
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
 * 2026-12-15      Jinhong Min      access 토큰을 개인키(RS256)로 서명, iss·aud 추가. 게이트웨이는 공개키로 검증만 한다
 * ==============================================
 */
@Slf4j
@Component
public class JwtTokenProvider {
    // RS256 은 2048비트 이상, HS256 은 32바이트(256비트) 이상의 키가 필요하다
    private static final int MIN_RSA_BITS = 2048;
    private static final int MIN_SECRET_BYTES = 32;
    private static final JwsHeader RS256_HEADER = JwsHeader.with(SignatureAlgorithm.RS256).build();
    private static final JwsHeader HS256_HEADER = JwsHeader.with(MacAlgorithm.HS256).build();

    // 설정값이 숫자만 있으면 밀리초로 해석된다. (예: 900000 = 15분, "15m"/"14d" 형식도 가능)
    private final Duration accessTokenExpiration;
    private final Duration refreshTokenExpiration;
    private final String issuer;
    private final String audience;
    // access 토큰: 개인키로 서명한다(RS256). 다른 앱은 공개키로 확인만 할 수 있고 만들 수는 없다
    // refresh 토큰: auth 만 만들고 확인하므로 비밀키 하나로 충분하다(HS256)
    private final JwtEncoder accessTokenEncoder;
    private final JwtEncoder refreshTokenEncoder;
    private final JwtDecoder accessTokenDecoder;
    private final JwtDecoder refreshTokenDecoder;

    public JwtTokenProvider(
            @Value("${nova.auth.jwt.access-token.private-key}") String accessPrivateKey,
            @Value("${nova.auth.jwt.refresh-token.secret}") String refreshSecretKey,
            @Value("${nova.auth.jwt.access-token.expiration}") Duration accessTokenExpiration,
            @Value("${nova.auth.jwt.refresh-token.expiration}") Duration refreshTokenExpiration,
            @Value("${nova.auth.jwt.issuer}") String issuer,
            @Value("${nova.auth.jwt.audience}") String audience
    ) {
        this.issuer = issuer;
        this.audience = audience;
        this.accessTokenExpiration = accessTokenExpiration;
        this.refreshTokenExpiration = refreshTokenExpiration;

        RSAPrivateCrtKey privateKey = toPrivateKey(accessPrivateKey, "nova.auth.jwt.access-token.private-key");
        RSAPublicKey publicKey = toPublicKey(privateKey);
        SecretKey refreshKey = toSecretKey(refreshSecretKey, "nova.auth.jwt.refresh-token.secret");
        this.accessTokenEncoder = NimbusJwtEncoder.withKeyPair(publicKey, privateKey).build();
        this.refreshTokenEncoder = new NimbusJwtEncoder(new ImmutableSecret<>(refreshKey));
        this.accessTokenDecoder = createAccessTokenDecoder(publicKey, issuer, audience);
        this.refreshTokenDecoder = createRefreshTokenDecoder(refreshKey);
    }

    /**
     * Access Token을 생성합니다.
     * userUuid와 Role, deviceId, 발급자(iss), 대상(aud)을 저장
     */
    public String createAccessToken(TokenDto.IssueRequest reqDto) {
        JwtClaimsSet claims = baseClaims(reqDto, accessTokenExpiration)
                .issuer(issuer)
                .audience(List.of(audience))
                .claim("role", reqDto.role().getCode())
                .build();
        return encode(accessTokenEncoder, RS256_HEADER, claims);
    }

    /**
     * Refresh Token을 생성합니다.
     * userUuid와 deviceId를 저장
     */
    public String createRefreshToken(TokenDto.IssueRequest reqDto) {
        return encode(refreshTokenEncoder, HS256_HEADER, baseClaims(reqDto, refreshTokenExpiration).build());
    }

    /**
     * AccessToken의 유효성(서명·형식·만료·발급자·대상)을 검증합니다.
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

    private static String encode(JwtEncoder encoder, JwsHeader header, JwtClaimsSet claims) {
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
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

    private static JwtDecoder createAccessTokenDecoder(RSAPublicKey key, String issuer, String audience) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withPublicKey(key).signatureAlgorithm(SignatureAlgorithm.RS256).build();
        decoder.setJwtValidator(JwtValidators.createDefaultWithValidators(List.of(
                new JwtTimestampValidator(Duration.ZERO),
                new JwtIssuerValidator(issuer),
                new JwtAudienceValidator(audience))));
        return decoder;
    }

    private static JwtDecoder createRefreshTokenDecoder(SecretKey key) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
        // Spring 기본값은 만료 후 60초까지 허용한다. 설정한 유효 시간을 그대로 지키도록 0초로 둔다
        decoder.setJwtValidator(JwtValidators.createDefaultWithValidators(List.of(new JwtTimestampValidator(Duration.ZERO))));
        return decoder;
    }

    /**
     * 설정 값(PKCS#8) → RSA 개인키. PEM 전체를 넣어도 되고, 머리말·줄바꿈을 뺀 한 줄(Base64)을 넣어도 된다.
     * 값이 잘못되면 시작할 때 실패하며, 오류에 키 값은 남기지 않는다.
     */
    private static RSAPrivateCrtKey toPrivateKey(String value, String propertyName) {
        try {
            byte[] der = Base64.getDecoder().decode(value.replaceAll("-----[A-Z ]+-----|\\s", ""));
            if (KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(der)) instanceof RSAPrivateCrtKey key
                    && key.getModulus().bitLength() >= MIN_RSA_BITS) {
                return key;
            }
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            log.error("{} 값을 RSA 개인키로 읽을 수 없습니다: {}", propertyName, e.getClass().getSimpleName());
        }
        throw new IllegalStateException(propertyName + " 값은 " + MIN_RSA_BITS + "비트 이상의 RSA 개인키(PKCS#8)여야 합니다.");
    }

    /** 개인키 안에 공개키 정보가 들어 있어 따로 설정하지 않는다 */
    private static RSAPublicKey toPublicKey(RSAPrivateCrtKey key) {
        try {
            return (RSAPublicKey) KeyFactory.getInstance("RSA")
                    .generatePublic(new RSAPublicKeySpec(key.getModulus(), key.getPublicExponent()));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("RSA 공개키를 만들 수 없습니다.", e);
        }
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
