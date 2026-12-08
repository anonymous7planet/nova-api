package com.nova.anonymousplanet.auth.service.jwt;

import com.nova.anonymousplanet.auth.dto.v1.TokenDto;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * JwtTokenProvider 단위 테스트
 * access 토큰과 refresh 토큰은 서로 다른 키로 서명·검증되어야 한다.
 */
class JwtTokenProviderTest {

    // HS256은 32바이트 이상의 키가 필요하다. (테스트 전용 값)
    private static final String ACCESS_SECRET = "test-access-secret-key-0123456789-abcdef";
    private static final String REFRESH_SECRET = "test-refresh-secret-key-0123456789-abcdef";
    private static final long EXPIRATION = 60L;

    private final JwtTokenProvider provider = new JwtTokenProvider(ACCESS_SECRET, REFRESH_SECRET, EXPIRATION, EXPIRATION);

    private static TokenDto.IssueRequest issueRequest() {
        return new TokenDto.IssueRequest(10L, "user-uuid-1", "device-1", UserRoleCode.USER, UserStatusCode.NORMAL);
    }

    @Test
    @DisplayName("refresh 토큰은 refresh 키로 서명되어 validateRefreshToken을 통과한다")
    void refreshTokenValidatesWithRefreshKey() {
        String refreshToken = provider.createRefreshToken(issueRequest());

        assertTrue(provider.validateRefreshToken(refreshToken));
    }

    @Test
    @DisplayName("refresh 토큰은 access 토큰으로 쓸 수 없다")
    void refreshTokenIsNotAccessToken() {
        String refreshToken = provider.createRefreshToken(issueRequest());

        assertFalse(provider.validateAccessToken(refreshToken));
    }

    @Test
    @DisplayName("access 토큰은 access 키로 검증되고 refresh 토큰으로 쓸 수 없다")
    void accessTokenIsNotRefreshToken() {
        String accessToken = provider.createAccessToken(issueRequest());

        assertTrue(provider.validateAccessToken(accessToken));
        assertFalse(provider.validateRefreshToken(accessToken));
    }

    @Test
    @DisplayName("refresh 토큰 클레임에는 회원 uuid와 deviceId가 담긴다")
    void refreshTokenClaims() {
        Claims claims = provider.getRefreshTokenClaims(provider.createRefreshToken(issueRequest()));

        assertEquals("user-uuid-1", claims.getSubject());
        assertEquals("device-1", claims.get("deviceId", String.class));
    }

    @Test
    @DisplayName("access 토큰 클레임에는 회원 uuid, 권한, deviceId가 담긴다")
    void accessTokenClaims() {
        Claims claims = provider.getAccessTokenClaims(provider.createAccessToken(issueRequest()));

        assertEquals("user-uuid-1", claims.getSubject());
        assertEquals(UserRoleCode.USER.getCode(), claims.get("role", String.class));
        assertEquals("device-1", claims.get("deviceId", String.class));
    }

    @Test
    @DisplayName("변조된 토큰은 검증에 실패하고, 클레임 파싱은 예외를 던진다")
    void tamperedToken() {
        String token = provider.createRefreshToken(issueRequest());
        String tampered = token.substring(0, token.length() - 2) + (token.endsWith("AA") ? "BB" : "AA");

        assertFalse(provider.validateRefreshToken(tampered));
        assertThrows(RuntimeException.class, () -> provider.getRefreshTokenClaims(tampered));
    }
}
