package com.nova.anonymousplanet.gateway.configuration.security;

import com.nova.anonymousplanet.gateway.configuration.properties.NovaGatewaySecurityProperties;
import com.nova.anonymousplanet.gateway.dto.RefreshTokenStoreDto;
import com.nova.anonymousplanet.gateway.service.jwt.JwtRefreshTokenStore;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.http.HttpHeaders;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.web.server.WebFilterChainProxy;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 실제 토큰으로 게이트웨이 인증 전체(토큰 꺼내기 → 서명·만료 → Redis 세션 → 오류 응답)를 확인한다.
 * 게이트웨이는 공개키만 가진다. 토큰은 라이브러리 없이 직접 만들어, 개인키가 없는 쪽이 만든 토큰이 모두 막히는지 본다.
 */
class JwtTokenVerificationTest {

    // 테스트 전용 키 (실행할 때마다 새로 만든다)
    private static final KeyPair KEY = rsaKeyPair(2048);
    private static final KeyPair OTHER_KEY = rsaKeyPair(2048);
    private static final String ISSUER = "nova-auth-service";
    private static final String AUDIENCE = "nova-api";
    private static final String API = "/api/system/v1/codes";

    private final JwtRefreshTokenStore store = mock(JwtRefreshTokenStore.class);
    private AnnotationConfigApplicationContext context;
    private WebTestClient client;

    @RestController
    static class OkController {
        @RequestMapping("/**")
        String ok() {
            return "ok";
        }
    }

    @BeforeEach
    void setUp() {
        when(store.get(new RefreshTokenStoreDto.GetRequest("user-uuid", "device-1")))
                .thenReturn(Optional.of(new RefreshTokenStoreDto.GetResponse(42L, "NORMAL")));

        context = new AnnotationConfigApplicationContext();
        context.registerBean(ReactiveJwtDecoder.class, () -> decoder(publicKey(KEY)));
        context.registerBean(JwtSessionAuthenticationConverter.class, () -> new JwtSessionAuthenticationConverter(store));
        context.registerBean(GatewayAuthenticationEntryPoint.class, GatewayAuthenticationEntryPoint::new);
        context.registerBean(NovaGatewaySecurityProperties.class,
                () -> new NovaGatewaySecurityProperties(List.of("/api/auth/v1/login", "/api/auth/v1/token/refresh")));
        context.registerBean(ManagementPortExchangeMatcher.class, ManagementPortExchangeMatcher::new);
        context.register(SecurityConfiguration.class);
        context.refresh();

        client = WebTestClient.bindToController(new OkController())
                .webFilter(new WebFilterChainProxy(context.getBean(SecurityWebFilterChain.class)))
                .build();
    }

    @AfterEach
    void tearDown() {
        context.close();
    }

    /** auth 가 만드는 access 토큰과 같은 내용 */
    private static String content(String algorithm, String issuer, String audience, long expiresInSeconds) {
        long now = Instant.now().getEpochSecond();
        String payload = """
                {"iss":"%s","aud":"%s","sub":"user-uuid","iat":%d,"exp":%d,"role":"ROLE_USER","deviceId":"device-1"}"""
                .formatted(issuer, audience, now - 900, now + expiresInSeconds);
        return base64("{\"alg\":\"%s\"}".formatted(algorithm).getBytes(StandardCharsets.UTF_8))
                + "." + base64(payload.getBytes(StandardCharsets.UTF_8));
    }

    private static String rsaToken(KeyPair key, String algorithm, String issuer, String audience, long expiresInSeconds) {
        String content = content(algorithm, issuer, audience, expiresInSeconds);
        try {
            Signature signature = Signature.getInstance("SHA256withRSA");
            signature.initSign(key.getPrivate());
            signature.update(content.getBytes(StandardCharsets.UTF_8));
            return content + "." + base64(signature.sign());
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    /** 정상 키·발급자·대상으로 만든 토큰 */
    private static String token(long expiresInSeconds) {
        return rsaToken(KEY, "RS256", ISSUER, AUDIENCE, expiresInSeconds);
    }

    private static String hmacToken(byte[] secret) {
        String content = content("HS256", ISSUER, AUDIENCE, 60);
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            return content + "." + base64(mac.doFinal(content.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String base64(byte[] value) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(value);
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

    private static String publicKey(KeyPair keyPair) {
        return Base64.getEncoder().encodeToString(keyPair.getPublic().getEncoded());
    }

    private static ReactiveJwtDecoder decoder(String publicKey) {
        return new JwtDecoderConfiguration().reactiveJwtDecoder(publicKey, ISSUER, AUDIENCE);
    }

    private WebTestClient.ResponseSpec call(String path, String authorization) {
        return client.get().uri(path).header(HttpHeaders.AUTHORIZATION, authorization).exchange();
    }

    private void assertRejected(String authorization, String expectedCode) {
        call(API, authorization)
                .expectStatus().isUnauthorized()
                .expectBody().jsonPath("$.error.code").isEqualTo(expectedCode);
    }

    @Test
    @DisplayName("auth의 개인키로 서명한 토큰은 통과한다")
    void acceptsTokenSignedByPrivateKey() {
        call(API, "Bearer " + token(60)).expectStatus().isOk();
    }

    @Test
    @DisplayName("만료된 토큰은 GATEWAY-401-04 (앱이 이 코드를 보고 재발급을 요청한다). 세션은 조회하지 않는다")
    void expiredToken() {
        assertRejected("Bearer " + token(-1), "GATEWAY-401-04");
        verify(store, never()).get(any());
    }

    @Test
    @DisplayName("다른 키로 서명한 토큰은 GATEWAY-401-02. 세션은 조회하지 않는다")
    void wrongSignature() {
        assertRejected("Bearer " + rsaToken(OTHER_KEY, "RS256", ISSUER, AUDIENCE, 60), "GATEWAY-401-02");
        verify(store, never()).get(any());
    }

    @Test
    @DisplayName("서명 없음(alg=none)이나 다른 알고리즘을 적은 토큰은 GATEWAY-401-02")
    void otherAlgorithm() {
        for (String algorithm : List.of("none", "RS512", "PS256", "HS256")) {
            assertRejected("Bearer " + rsaToken(KEY, algorithm, ISSUER, AUDIENCE, 60), "GATEWAY-401-02");
        }
    }

    @Test
    @DisplayName("공개된 공개키를 비밀키처럼 써서 만든 가짜 토큰(HS256)은 GATEWAY-401-02")
    void publicKeyUsedAsSecret() {
        assertRejected("Bearer " + hmacToken(KEY.getPublic().getEncoded()), "GATEWAY-401-02");
        assertRejected("Bearer " + hmacToken(publicKey(KEY).getBytes(StandardCharsets.UTF_8)), "GATEWAY-401-02");
        verify(store, never()).get(any());
    }

    @Test
    @DisplayName("발급자(iss)나 대상(aud)이 다르면 서명이 맞아도 GATEWAY-401-02")
    void otherIssuerOrAudience() {
        assertRejected("Bearer " + rsaToken(KEY, "RS256", "other", AUDIENCE, 60), "GATEWAY-401-02");
        assertRejected("Bearer " + rsaToken(KEY, "RS256", ISSUER, "other", 60), "GATEWAY-401-02");
        verify(store, never()).get(any());
    }

    @Test
    @DisplayName("형식이 잘못된 토큰은 GATEWAY-401-02")
    void malformedToken() {
        assertRejected("Bearer not-a-jwt", "GATEWAY-401-02");
        assertRejected("Bearer a.b.c", "GATEWAY-401-02");
        assertRejected("Bearer 한글 토큰", "GATEWAY-401-02");
    }

    @Test
    @DisplayName("로그아웃해서 세션이 없으면 토큰 시간이 남아 있어도 GATEWAY-401-02")
    void loggedOut() {
        when(store.get(any())).thenReturn(Optional.empty());

        assertRejected("Bearer " + token(60), "GATEWAY-401-02");
    }

    @Test
    @DisplayName("토큰이 없으면 GATEWAY-401-01")
    void noToken() {
        client.get().uri(API).exchange()
                .expectStatus().isUnauthorized()
                .expectBody().jsonPath("$.error.code").isEqualTo("GATEWAY-401-01");
    }

    @Test
    @DisplayName("로그인·토큰 재발급은 만료되거나 잘못된 토큰이 헤더에 남아 있어도 열린다")
    void freePathsIgnoreToken() {
        for (String path : List.of("/api/auth/v1/login", "/api/auth/v1/token/refresh")) {
            call(path, "Bearer " + token(-1)).expectStatus().isOk();
            call(path, "Bearer not-a-jwt").expectStatus().isOk();
        }
        verify(store, never()).get(any());
    }

    @Test
    @DisplayName("공개키가 잘못됐거나 2048비트보다 짧으면 시작할 때 실패한다")
    void invalidPublicKeyFailsFast() {
        for (String invalid : List.of("", "not-a-key", publicKey(rsaKeyPair(1024)))) {
            assertThrows(IllegalStateException.class, () -> decoder(invalid));
        }
    }

    @Test
    @DisplayName("공개키는 PEM 형식(머리말·줄바꿈 포함)으로도 넣을 수 있다")
    void acceptsPemPublicKey() {
        String pem = "-----BEGIN PUBLIC KEY-----\n"
                + Base64.getMimeEncoder().encodeToString(KEY.getPublic().getEncoded()) + "\n-----END PUBLIC KEY-----\n";

        assertEquals("user-uuid", decoder(pem).decode(token(60)).block().getSubject());
    }
}
