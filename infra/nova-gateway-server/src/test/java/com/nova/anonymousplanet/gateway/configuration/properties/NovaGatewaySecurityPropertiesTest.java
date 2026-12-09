package com.nova.anonymousplanet.gateway.configuration.properties;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.server.PathContainer;
import org.springframework.web.util.pattern.PathPatternParser;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * gateway 인증 제외 경로(free path) 검사
 * SecurityConfiguration의 ServerWebExchangeMatchers.pathMatchers와 같은 PathPattern 방식으로 매칭한다.
 */
class NovaGatewaySecurityPropertiesTest {

    private final List<String> freePaths = new NovaGatewaySecurityProperties(List.of()).getFinalFreePaths();

    private boolean isFree(String path) {
        PathContainer container = PathContainer.parsePath(path);
        return freePaths.stream().anyMatch(pattern -> PathPatternParser.defaultInstance.parse(pattern).matches(container));
    }

    @Test
    @DisplayName("로그인·재발급·현재 기기 로그아웃은 인증 없이 통과한다")
    void publicAuthPaths() {
        assertTrue(isFree("/api/auth/v1/login"));
        assertTrue(isFree("/api/auth/v1/token/refresh"));
        assertTrue(isFree("/api/auth/v1/logout"));
    }

    @Test
    @DisplayName("전체 로그아웃은 인증이 필요하다")
    void logoutAllRequiresAuthentication() {
        assertFalse(isFree("/api/auth/v1/logout/all"));
    }

    @Test
    @DisplayName("재발급 하위 경로(이전 로그아웃 API 주소)는 더 이상 인증 없이 통과하지 않는다")
    void refreshSubPathsRequireAuthentication() {
        assertFalse(isFree("/api/auth/v1/token/refresh/device-1"));
    }
}
