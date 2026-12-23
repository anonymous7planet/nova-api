package com.nova.anonymousplanet.auth.service.jwt;

import com.nova.anonymousplanet.auth.dto.v1.TokenDto;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.convert.ApplicationConversionService;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPublicKey;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;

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
    private static final KeyPair ACCESS_KEY = rsaKeyPair(2048);
    private static final String ACCESS_PRIVATE_KEY = base64(ACCESS_KEY);
    private static final String ISSUER = "nova-auth-service";
    private static final String AUDIENCE = "nova-api";
    private static final String REFRESH_SECRET = "test-refresh-secret-key-0123456789-abcdef";
    private static final Duration ACCESS_EXPIRATION = Duration.ofMinutes(15);
    private static final Duration REFRESH_EXPIRATION = Duration.ofDays(14);

    private final JwtTokenProvider provider = provider(ACCESS_PRIVATE_KEY, REFRESH_SECRET, ISSUER, AUDIENCE);

    private static JwtTokenProvider provider(String privateKey, String refreshSecret, String issuer, String audience) {
        return new JwtTokenProvider(privateKey, refreshSecret, ACCESS_EXPIRATION, REFRESH_EXPIRATION, issuer, audience);
    }

    private static KeyPair rsaKeyPair(int bits) {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(bits);
            return generator.generateKeyPair();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String base64(KeyPair keyPair) {
        return Base64.getEncoder().encodeToString(keyPair.getPrivate().getEncoded());
    }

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
        Jwt jwt = provider.getRefreshTokenClaims(provider.createRefreshToken(issueRequest()));

        assertEquals("user-uuid-1", jwt.getSubject());
        assertEquals("device-1", jwt.getClaimAsString("deviceId"));
    }

    @Test
    @DisplayName("access 토큰 클레임에는 회원 uuid, 권한, deviceId가 담긴다")
    void accessTokenClaims() {
        Jwt jwt = provider.getAccessTokenClaims(provider.createAccessToken(issueRequest()));

        assertEquals("user-uuid-1", jwt.getSubject());
        assertEquals(UserRoleCode.USER.getCode(), jwt.getClaimAsString("role"));
        assertEquals("device-1", jwt.getClaimAsString("deviceId"));
    }

    @Test
    @DisplayName("변조된 토큰은 검증에 실패하고, 클레임 파싱은 예외를 던진다")
    void tamperedToken() {
        String token = provider.createRefreshToken(issueRequest());
        String tampered = token.substring(0, token.length() - 2) + (token.endsWith("AA") ? "BB" : "AA");

        assertFalse(provider.validateRefreshToken(tampered));
        assertThrows(JwtException.class, () -> provider.getRefreshTokenClaims(tampered));
    }

    @Test
    @DisplayName("access 토큰은 발급 시각부터 설정한 시간(15분) 뒤에 만료된다")
    void accessTokenExpiration() {
        Jwt jwt = provider.getAccessTokenClaims(provider.createAccessToken(issueRequest()));

        long seconds = Duration.between(jwt.getIssuedAt(), jwt.getExpiresAt()).toSeconds();
        assertEquals(ACCESS_EXPIRATION.toSeconds(), seconds);
    }

    @Test
    @DisplayName("refresh 토큰은 발급 시각부터 설정한 시간(14일) 뒤에 만료된다")
    void refreshTokenExpiration() {
        Jwt jwt = provider.getRefreshTokenClaims(provider.createRefreshToken(issueRequest()));

        long seconds = Duration.between(jwt.getIssuedAt(), jwt.getExpiresAt()).toSeconds();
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

    @Test
    @DisplayName("예전 방식(jjwt)과 같은 형식의 refresh 토큰도 그대로 검증된다 (기존 로그인 유지)")
    void acceptsExistingTokenFormat() throws Exception {
        long now = Instant.now().getEpochSecond();

        Jwt jwt = provider.getRefreshTokenClaims(existingRefreshToken(now, now + 60));

        assertEquals("user-uuid-1", jwt.getSubject());
        assertEquals("device-1", jwt.getClaimAsString("deviceId"));
    }

    @Test
    @DisplayName("만료된 토큰은 1초만 지나도 검증에 실패한다 (Spring 기본 60초 여유를 쓰지 않는다)")
    void expiredToken() throws Exception {
        long now = Instant.now().getEpochSecond();

        assertFalse(provider.validateRefreshToken(existingRefreshToken(now - 60, now - 1)));
    }

    @Test
    @DisplayName("토큰이 없거나 형식이 잘못되면 예외 없이 false")
    void malformedToken() {
        assertFalse(provider.validateRefreshToken("not-a-jwt"));
        assertFalse(provider.validateRefreshToken(""));
        assertFalse(provider.validateRefreshToken(null));
    }

    @Test
    @DisplayName("서명 키가 32바이트보다 짧으면 시작할 때 실패한다")
    void shortSecretFailsFast() {
        assertThrows(IllegalStateException.class,
                () -> provider(ACCESS_PRIVATE_KEY, "short", ISSUER, AUDIENCE));
    }

    @Test
    @DisplayName("access 토큰은 RS256으로 서명되고, 짝이 되는 공개키만으로 확인할 수 있다")
    void accessTokenVerifiedByPublicKeyOnly() {
        Jwt jwt = NimbusJwtDecoder.withPublicKey((RSAPublicKey) ACCESS_KEY.getPublic()).build()
                .decode(provider.createAccessToken(issueRequest()));

        assertEquals("RS256", jwt.getHeaders().get("alg"));
        assertEquals(ISSUER, jwt.getClaimAsString("iss"));
        assertEquals(List.of(AUDIENCE), jwt.getAudience());
    }

    @Test
    @DisplayName("키·발급자·대상 중 하나라도 다른 access 토큰은 검증에 실패한다")
    void rejectsOtherKeyIssuerAudience() {
        assertFalse(provider.validateAccessToken(
                provider(base64(rsaKeyPair(2048)), REFRESH_SECRET, ISSUER, AUDIENCE).createAccessToken(issueRequest())));
        assertFalse(provider.validateAccessToken(
                provider(ACCESS_PRIVATE_KEY, REFRESH_SECRET, "other", AUDIENCE).createAccessToken(issueRequest())));
        assertFalse(provider.validateAccessToken(
                provider(ACCESS_PRIVATE_KEY, REFRESH_SECRET, ISSUER, "other").createAccessToken(issueRequest())));
    }

    @Test
    @DisplayName("개인키는 PEM 형식(머리말·줄바꿈 포함)으로도 넣을 수 있다")
    void acceptsPemPrivateKey() {
        String pem = "-----BEGIN PRIVATE KEY-----\n"
                + Base64.getMimeEncoder().encodeToString(ACCESS_KEY.getPrivate().getEncoded())
                + "\n-----END PRIVATE KEY-----\n";

        assertTrue(provider.validateAccessToken(
                provider(pem, REFRESH_SECRET, ISSUER, AUDIENCE).createAccessToken(issueRequest())));
    }

    @Test
    @DisplayName("개인키가 잘못됐거나 2048비트보다 짧으면 시작할 때 실패하고, 오류에 키 값이 나오지 않는다")
    void invalidPrivateKeyFailsFast() {
        for (String invalid : List.of("", "not-a-key", base64(rsaKeyPair(1024)))) {
            IllegalStateException e = assertThrows(IllegalStateException.class,
                    () -> provider(invalid, REFRESH_SECRET, ISSUER, AUDIENCE));
            assertTrue(e.getMessage().startsWith("nova.auth.jwt.access-token.private-key"));
            assertTrue(invalid.isEmpty() || !e.getMessage().contains(invalid));
        }
    }

    /** jjwt 가 만들던 것과 같은 형식: 헤더에 alg 만 있다 */
    private static String existingRefreshToken(long issuedAt, long expiresAt) throws Exception {
        Base64.Encoder encoder = Base64.getUrlEncoder().withoutPadding();
        String payload = "{\"sub\":\"user-uuid-1\",\"iat\":%d,\"exp\":%d,\"deviceId\":\"device-1\"}".formatted(issuedAt, expiresAt);
        String content = encoder.encodeToString("{\"alg\":\"HS256\"}".getBytes(StandardCharsets.UTF_8))
                + "." + encoder.encodeToString(payload.getBytes(StandardCharsets.UTF_8));
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(REFRESH_SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return content + "." + encoder.encodeToString(mac.doFinal(content.getBytes(StandardCharsets.UTF_8)));
    }

    @org.junit.jupiter.params.ParameterizedTest(name = "{0}")
    @org.junit.jupiter.params.provider.ValueSource(strings = {
            "nova.auth.jwt.access-token.private-key", "nova.auth.jwt.refresh-token.secret"})
    @DisplayName("JWT 키의 환경 변수가 없으면(${...} 그대로) 그 글자를 키로 쓰지 않고 시작에 실패한다")
    void failsWhenKeyVariableIsMissing(String property) {
        new org.springframework.boot.test.context.runner.ApplicationContextRunner()
                .withConfiguration(org.springframework.boot.autoconfigure.AutoConfigurations.of(
                        org.springframework.boot.autoconfigure.context.PropertyPlaceholderAutoConfiguration.class))
                .withUserConfiguration(JwtTokenProvider.class)
                .withPropertyValues(
                        "nova.auth.jwt.access-token.private-key=unused", "nova.auth.jwt.refresh-token.secret=unused",
                        "nova.auth.jwt.access-token.expiration=15m", "nova.auth.jwt.refresh-token.expiration=14d",
                        "nova.auth.jwt.issuer=nova", "nova.auth.jwt.audience=nova")
                .withPropertyValues(property + "=${NOT_SET_JWT_KEY}")
                .run(context -> org.assertj.core.api.Assertions.assertThat(context.getStartupFailure())
                        .rootCause().hasMessageContaining("NOT_SET_JWT_KEY"));
    }
}
