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
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 실제 토큰으로 게이트웨이 인증 전체(토큰 꺼내기 → 서명·만료 → Redis 세션 → 오류 응답)를 확인한다.
 * 토큰은 라이브러리 없이 직접 만든다: 예전(jjwt)에 발급한 토큰과 같은 형식(헤더에 alg 만 있음)이 계속 통해야 한다.
 */
class JwtTokenVerificationTest {

    // 테스트 전용 값 (32바이트 이상)
    private static final String ACCESS_SECRET = "test-access-secret-0123456789abcdef0123456789";
    private static final String OTHER_SECRET = "test-other-secret-0123456789abcdef01234567890";
    private static final String API = "/api/system/v1/codes";
    private static final String HS256 = "{\"alg\":\"HS256\"}";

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
        context.registerBean(ReactiveJwtDecoder.class, () -> new JwtDecoderConfiguration().reactiveJwtDecoder(ACCESS_SECRET));
        context.registerBean(JwtSessionAuthenticationConverter.class, () -> new JwtSessionAuthenticationConverter(store));
        context.registerBean(GatewayAuthenticationEntryPoint.class, GatewayAuthenticationEntryPoint::new);
        context.registerBean(NovaGatewaySecurityProperties.class, () -> new NovaGatewaySecurityProperties(List.of()));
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

    private static String token(String secret, String header, long expiresInSeconds) {
        long now = Instant.now().getEpochSecond();
        String payload = """
                {"sub":"user-uuid","iat":%d,"exp":%d,"role":"ROLE_USER","deviceId":"device-1"}"""
                .formatted(now - 900, now + expiresInSeconds);
        Base64.Encoder encoder = Base64.getUrlEncoder().withoutPadding();
        String content = encoder.encodeToString(header.getBytes(StandardCharsets.UTF_8))
                + "." + encoder.encodeToString(payload.getBytes(StandardCharsets.UTF_8));
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return content + "." + encoder.encodeToString(mac.doFinal(content.getBytes(StandardCharsets.UTF_8)));
        } catch (java.security.GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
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
    @DisplayName("예전 방식(jjwt)과 같은 형식의 토큰도 그대로 통과한다 (기존 로그인 유지)")
    void acceptsExistingTokenFormat() {
        call(API, "Bearer " + token(ACCESS_SECRET, HS256, 60)).expectStatus().isOk();
    }

    @Test
    @DisplayName("만료된 토큰은 GATEWAY-401-04 (앱이 이 코드를 보고 재발급을 요청한다). 세션은 조회하지 않는다")
    void expiredToken() {
        assertRejected("Bearer " + token(ACCESS_SECRET, HS256, -1), "GATEWAY-401-04");
        verify(store, never()).get(any());
    }

    @Test
    @DisplayName("다른 키로 서명한 토큰은 GATEWAY-401-02. 세션은 조회하지 않는다")
    void wrongSignature() {
        assertRejected("Bearer " + token(OTHER_SECRET, HS256, 60), "GATEWAY-401-02");
        verify(store, never()).get(any());
    }

    @Test
    @DisplayName("서명 없음(alg=none)이나 다른 알고리즘을 적은 토큰은 GATEWAY-401-02")
    void otherAlgorithm() {
        assertRejected("Bearer " + token(ACCESS_SECRET, "{\"alg\":\"none\"}", 60), "GATEWAY-401-02");
        assertRejected("Bearer " + token(ACCESS_SECRET, "{\"alg\":\"HS512\"}", 60), "GATEWAY-401-02");
        assertRejected("Bearer " + token(ACCESS_SECRET, "{\"alg\":\"RS256\"}", 60), "GATEWAY-401-02");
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

        assertRejected("Bearer " + token(ACCESS_SECRET, HS256, 60), "GATEWAY-401-02");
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
            call(path, "Bearer " + token(ACCESS_SECRET, HS256, -1)).expectStatus().isOk();
            call(path, "Bearer not-a-jwt").expectStatus().isOk();
        }
        verify(store, never()).get(any());
    }

    @Test
    @DisplayName("서명 키가 32바이트보다 짧으면 시작할 때 실패한다")
    void shortSecretFailsFast() {
        assertThrows(IllegalStateException.class, () -> new JwtDecoderConfiguration().reactiveJwtDecoder("short-secret"));
    }
}
