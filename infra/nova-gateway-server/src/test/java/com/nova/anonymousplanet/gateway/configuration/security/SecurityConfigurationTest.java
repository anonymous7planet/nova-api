package com.nova.anonymousplanet.gateway.configuration.security;

import com.nova.anonymousplanet.gateway.configuration.properties.NovaGatewaySecurityProperties;
import com.nova.anonymousplanet.gateway.dto.RefreshTokenStoreDto;
import com.nova.anonymousplanet.gateway.service.jwt.JwtRefreshTokenStore;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.web.server.WebFilterChainProxy;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 게이트웨이 경로별 권한 검증 (관리 경로는 ADMIN 만, 헬스체크는 누구나)
 * - 실제 JWT 대신 토큰 문자열 "super"/"admin"/"user" 로 권한을 정하는 가짜 디코더를 쓴다.
 */
class SecurityConfigurationTest {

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
        ReactiveJwtDecoder decoder = token -> Mono.just(Jwt.withTokenValue(token)
                .header("alg", "HS256")
                .subject("user-uuid")
                .claim("deviceId", "device-1")
                .claim("role", "super".equals(token) ? "ROLE_SYSTEM" : "admin".equals(token) ? "ROLE_ADMIN" : "ROLE_USER")
                .build());
        JwtRefreshTokenStore store = mock(JwtRefreshTokenStore.class);
        when(store.get(any())).thenReturn(Optional.of(new RefreshTokenStoreDto.GetResponse(1L, "NORMAL")));

        context = new AnnotationConfigApplicationContext();
        context.registerBean(ReactiveJwtDecoder.class, () -> decoder);
        context.registerBean(JwtSessionAuthenticationConverter.class, () -> new JwtSessionAuthenticationConverter(store));
        context.registerBean(GatewayAuthenticationEntryPoint.class, GatewayAuthenticationEntryPoint::new);
        // 운영자가 YAML 공개 경로에 관리 경로를 넣어도 열리면 안 된다
        context.registerBean(NovaGatewaySecurityProperties.class,
                () -> new NovaGatewaySecurityProperties(List.of(
                        "/api/auth/v1/login", "/nova/management/busrefresh", "/nova/management/metrics")));
        context.registerBean(ManagementPortExchangeMatcher.class, ManagementPortExchangeMatcher::new);
        context.register(SecurityConfiguration.class);
        context.refresh();

        SecurityWebFilterChain chain = context.getBean(SecurityWebFilterChain.class);
        client = WebTestClient.bindToController(new OkController())
                .webFilter(new WebFilterChainProxy(chain))
                .build();
    }

    @AfterEach
    void tearDown() {
        context.close();
    }

    @Test
    @DisplayName("헬스체크는 로그인 없이 열린다")
    void healthIsPublic() {
        client.get().uri("/nova/management/health").exchange().expectStatus().isOk();
    }

    @Test
    @DisplayName("관리 경로는 로그인하지 않으면 401")
    void managementRequiresLogin() {
        client.post().uri("/nova/management/busrefresh").exchange().expectStatus().isUnauthorized();
    }

    @Test
    @DisplayName("로그인 필요(401)·권한 부족(403) 오류 메시지는 요청 언어로 나간다")
    void securityErrorsAreTranslated() {
        client.get().uri("/api/auth/v1/users/me").header("Accept-Language", "en-US")
                .exchange().expectStatus().isUnauthorized()
                .expectBody().jsonPath("$.error.code").isEqualTo("GATEWAY-401-01")
                .jsonPath("$.error.message").isEqualTo("Sign-in is required for this service.");
        client.get().uri("/nova/management/metrics").header("Authorization", "Bearer user").header("Accept-Language", "zh-CN")
                .exchange().expectStatus().isForbidden()
                .expectBody().jsonPath("$.error.code").isEqualTo("GATEWAY-403-03")
                .jsonPath("$.error.message").isEqualTo("您没有使用该功能的权限。");
    }

    @Test
    @DisplayName("관리 경로는 일반 회원이면 403")
    void managementForbiddenForUser() {
        client.get().uri("/nova/management/metrics")
                .header("Authorization", "Bearer user")
                .exchange().expectStatus().isForbidden();
    }

    @Test
    @DisplayName("관리 경로는 최고관리자면 허용하고, 관리자(ROLE_ADMIN)는 403")
    void managementAllowedOnlyForSuperAdmin() {
        client.post().uri("/nova/management/busrefresh")
                .header("Authorization", "Bearer super")
                .exchange().expectStatus().isOk();
        client.post().uri("/nova/management/busrefresh")
                .header("Authorization", "Bearer admin")
                .exchange().expectStatus().isForbidden();
    }

    @Test
    @DisplayName("공개 API(로그인)는 계속 로그인 없이 열린다")
    void loginStillPublic() {
        client.post().uri("/api/auth/v1/login").exchange().expectStatus().isOk();
    }

    @Test
    @DisplayName("그 밖의 API는 로그인한 일반 회원이면 허용")
    void otherApiAllowedForUser() {
        client.get().uri("/api/auth/v1/users/me")
                .header("Authorization", "Bearer user")
                .exchange().expectStatus().isOk();
    }
}
