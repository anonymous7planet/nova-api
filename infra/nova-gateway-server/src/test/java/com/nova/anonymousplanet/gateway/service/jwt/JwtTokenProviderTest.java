package com.nova.anonymousplanet.gateway.service.jwt;

import com.nova.anonymousplanet.gateway.constant.GatewayErrorCode;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * gateway JwtTokenProvider: access 토큰 검증과 클레임 추출 (유효 시간 설정 없이 토큰의 exp로 만료 판단)
 */
class JwtTokenProviderTest {

    // 테스트 전용 값 (32바이트 이상)
    private static final String ACCESS_SECRET = "test-access-secret-0123456789abcdef0123456789";
    private static final String OTHER_SECRET = "test-other-secret-0123456789abcdef01234567890";

    private final JwtTokenProvider provider = new JwtTokenProvider(ACCESS_SECRET);

    /** auth JwtTokenProvider.createAccessToken과 같은 형식 */
    private static String accessToken(String secret, long expiresInMillis) {
        SecretKey key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        Date now = new Date();
        return Jwts.builder()
                .subject("user-uuid")
                .issuedAt(now)
                .expiration(new Date(now.getTime() + expiresInMillis))
                .claim("role", "USER")
                .claim("deviceId", "device-1")
                .signWith(key, Jwts.SIG.HS256)
                .compact();
    }

    @Test
    @DisplayName("정상 토큰은 검증을 통과하고 uuid·role·deviceId를 꺼낼 수 있다")
    void validTokenAndClaims() {
        String token = accessToken(ACCESS_SECRET, 60_000);

        assertNull(provider.validateAccessToken(token));
        assertEquals("user-uuid", provider.getUserUuid(token));
        assertEquals("USER", provider.getRole(token));
        assertEquals("device-1", provider.getDeviceId(token));
    }

    @Test
    @DisplayName("만료된 토큰은 TOKEN_EXPIRED (유효 시간 설정 없이 토큰의 exp로 판단)")
    void expiredToken() {
        String token = accessToken(ACCESS_SECRET, -1_000);

        Map<String, String> error = provider.validateAccessToken(token);

        assertEquals(GatewayErrorCode.TOKEN_EXPIRED.getCode(), error.get("code"));
    }

    @Test
    @DisplayName("다른 키로 서명한 토큰은 TOKEN_INVALID")
    void wrongSignature() {
        String token = accessToken(OTHER_SECRET, 60_000);

        Map<String, String> error = provider.validateAccessToken(token);

        assertEquals(GatewayErrorCode.TOKEN_INVALID.getCode(), error.get("code"));
    }

    @Test
    @DisplayName("형식이 잘못된 토큰은 TOKEN_INVALID")
    void malformedToken() {
        Map<String, String> error = provider.validateAccessToken("not-a-jwt");

        assertEquals(GatewayErrorCode.TOKEN_INVALID.getCode(), error.get("code"));
    }
}
