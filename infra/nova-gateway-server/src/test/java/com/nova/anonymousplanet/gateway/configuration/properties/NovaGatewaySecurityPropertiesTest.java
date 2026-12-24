package com.nova.anonymousplanet.gateway.configuration.properties;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.server.PathContainer;
import org.springframework.web.util.pattern.PathPatternParser;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * gateway 인증 제외 경로(free path) 검사
 * SecurityConfiguration의 ServerWebExchangeMatchers.pathMatchers와 같은 PathPattern 방식으로 매칭한다.
 * 목록은 설정 저장소 nova-gateway-server.yml 의 nova.security.free-paths 와 같은 값을 쓴다.
 */
class NovaGatewaySecurityPropertiesTest {

    /** 설정 저장소(nova-gateway-server.yml)의 공개 주소와 같은 값 */
    static final List<String> CONFIG_FREE_PATHS = List.of(
            "/api/auth/v1/signup",
            "/api/auth/v1/signup/availability",
            "/api/auth/v1/signup/email/code",
            "/api/auth/v1/signup/email/verify",
            "/api/auth/v1/login",
            "/api/auth/v1/login/admin",
            "/api/auth/v1/login/admin/password",
            "/api/auth/v1/password/reset",
            "/api/auth/v1/password/reset/code",
            "/api/auth/v1/token/refresh",
            "/api/auth/v1/logout",
            "/api/system/v1/codes/**"
    );

    private static boolean isFree(List<String> freePaths, String path) {
        PathContainer container = PathContainer.parsePath(path);
        return new NovaGatewaySecurityProperties(freePaths).getFinalFreePaths().stream()
                .anyMatch(pattern -> PathPatternParser.defaultInstance.parse(pattern).matches(container));
    }

    private static boolean isFree(String path) {
        return isFree(CONFIG_FREE_PATHS, path);
    }

    @Test
    @DisplayName("설정에 적은 로그인·가입·비밀번호 찾기·재발급·현재 기기 로그아웃·공통 코드는 인증 없이 통과한다")
    void configuredPathsArePublic() {
        assertTrue(isFree("/api/auth/v1/signup"));
        assertTrue(isFree("/api/auth/v1/signup/availability"));
        assertTrue(isFree("/api/auth/v1/signup/email/code"));
        assertTrue(isFree("/api/auth/v1/signup/email/verify"));
        assertTrue(isFree("/api/auth/v1/login"));
        assertTrue(isFree("/api/auth/v1/login/admin"));
        assertTrue(isFree("/api/auth/v1/login/admin/password"));
        assertTrue(isFree("/api/auth/v1/password/reset"));
        assertTrue(isFree("/api/auth/v1/password/reset/code"));
        assertTrue(isFree("/api/auth/v1/token/refresh"));
        assertTrue(isFree("/api/auth/v1/logout"));
        assertTrue(isFree("/api/system/v1/codes/enums"));
        assertTrue(isFree("/api/system/v1/codes/groups/HOBBY"));
    }

    @Test
    @DisplayName("설정에 없는 주소(전체 로그아웃, 재발급 하위 경로, 관리자 API)는 인증이 필요하다")
    void otherPathsRequireAuthentication() {
        assertFalse(isFree("/api/auth/v1/logout/all"));
        assertFalse(isFree("/api/auth/v1/token/refresh/device-1"));
        assertFalse(isFree("/api/auth/v1/admin/users/u-1/sessions"));
    }

    @Test
    @DisplayName("예전 public 주소 규칙은 더 이상 인증 없이 통과하지 않는다")
    void oldPublicRuleRemoved() {
        assertFalse(isFree("/api/system/v1/code/public/system"));
        assertFalse(isFree("/api/auth/v1/anything/public/x"));
    }

    @Test
    @DisplayName("목록이 비어 있으면 업무 API는 모두 인증이 필요하고, 헬스체크·Swagger만 열린다")
    void emptyListClosesBusinessApis() {
        assertFalse(isFree(List.of(), "/api/auth/v1/login"));
        assertTrue(isFree(List.of(), "/nova/management/health"));
        assertTrue(isFree(List.of(), "/swagger-ui/index.html"));
    }

    @Test
    @DisplayName("빈 값은 무시하고 앞뒤 공백은 지운다")
    void blankValuesIgnored() {
        NovaGatewaySecurityProperties properties = new NovaGatewaySecurityProperties(Arrays.asList(" /api/auth/v1/login ", "", null));

        assertThat(properties.freePaths()).containsExactly("/api/auth/v1/login");
    }

    @ParameterizedTest
    @ValueSource(strings = {"/**", "/api/**", "/api/auth/**", "/api/auth/v1/**", "/api/*/v1/**"})
    @DisplayName("너무 넓은 주소는 시작할 때 실패한다")
    void tooBroadPathRejected(String path) {
        assertThatThrownBy(() -> new NovaGatewaySecurityProperties(List.of(path)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining(path);
    }
}
