package com.nova.anonymousplanet.auth.service.jwt;

import com.nova.anonymousplanet.auth.dto.v1.TokenDto;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.convert.ApplicationConversionService;

import java.time.Duration;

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
    private static final Duration ACCESS_EXPIRATION = Duration.ofMinutes(15);
    private static final Duration REFRESH_EXPIRATION = Duration.ofDays(14);

    private final JwtTokenProvider provider = new JwtTokenProvider(ACCESS_SECRET, REFRESH_SECRET, ACCESS_EXPIRATION, REFRESH_EXPIRATION);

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

    @Test
    @DisplayName("access 토큰은 발급 시각부터 설정한 시간(15분) 뒤에 만료된다")
    void accessTokenExpiration() {
        Claims claims = provider.getAccessTokenClaims(provider.createAccessToken(issueRequest()));

        long seconds = (claims.getExpiration().getTime() - claims.getIssuedAt().getTime()) / 1000;
        assertEquals(ACCESS_EXPIRATION.toSeconds(), seconds);
    }

    @Test
    @DisplayName("refresh 토큰은 발급 시각부터 설정한 시간(14일) 뒤에 만료된다")
    void refreshTokenExpiration() {
        Claims claims = provider.getRefreshTokenClaims(provider.createRefreshToken(issueRequest()));

        long seconds = (claims.getExpiration().getTime() - claims.getIssuedAt().getTime()) / 1000;
        assertEquals(REFRESH_EXPIRATION.toSeconds(), seconds);
    }

    @Test
    @DisplayName("숫자만 있는 설정값은 밀리초로 해석된다 (설정 저장소의 900000 = 15분, 1209600000 = 14일)")
    void numericConfigIsMilliseconds() {
        ApplicationConversionService conversion = (ApplicationConversionService) ApplicationConversionService.getSharedInstance();

        assertEquals(Duration.ofMinutes(15), conversion.convert("900000", Duration.class));
        assertEquals(Duration.ofDays(14), conversion.convert("1209600000", Duration.class));
        assertEquals(Duration.ofMinutes(15), conversion.convert("15m", Duration.class));
    }
}
