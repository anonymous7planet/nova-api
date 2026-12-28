package com.nova.anonymousplanet.gateway.filter;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import reactor.core.publisher.Mono;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 게이트웨이를 거쳐 서비스 관리 경로로 가는 요청 차단 검증
 */
class ServiceManagementBlockFilterTest {

    private final ServiceManagementBlockFilter filter = new ServiceManagementBlockFilter();

    @ParameterizedTest
    @ValueSource(strings = {
            "/nova/management",
            "/nova/management/busrefresh",
            "/nova/management/health",           // 서비스 헬스체크도 게이트웨이로는 열지 않는다 (Eureka 가 직접 확인)
            "//nova//management/env",            // 연속된 /
            "/nova/./management/env",            // 현재 경로 표시
            "/x/../nova/management/env",         // 상위 경로 이동
            "/nova;jsessionid=1/management/env", // ; 파라미터
            "/nova/%6Danagement/env",            // %인코딩
            "/NOVA/Management/env",              // 대소문자
            "/internal",                         // 서비스끼리만 쓰는 API
            "/internal/v1/accounts/1/suspend",
            "//internal/v1/accounts/1/suspend",
            "/v1/../internal/v1/accounts/1/suspend",
            "/%69nternal/v1/accounts/1/suspend",
            "/internal;a=1/v1/accounts/1/suspend",
            "/Internal/v1/accounts/1/suspend"
    })
    @DisplayName("서비스 관리 경로·내부 API 와 그 우회 형태를 모두 막을 경로로 본다")
    void detectsManagementPaths(String path) {
        assertThat(ServiceManagementBlockFilter.isBlockedPath(path)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"/v1/login", "/v1/users/nova/management", "/nova/managementx", "/internals", "/v1/internal/accounts", "/v3/api-docs", "/"})
    @DisplayName("일반 API 경로는 막을 경로로 보지 않는다")
    void ignoresNormalPaths(String path) {
        assertThat(ServiceManagementBlockFilter.isBlockedPath(path)).isFalse();
    }

    @Test
    @DisplayName("관리 경로면 서비스로 보내지 않고 404로 답한다")
    void blocksManagementPath() {
        MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.post("/nova/management/busrefresh"));
        GatewayFilterChain chain = mock(GatewayFilterChain.class);

        filter.filter(exchange, chain).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        verify(chain, never()).filter(any());
    }

    @Test
    @DisplayName("일반 경로면 다음 필터로 넘긴다")
    void passesNormalPath() {
        MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/v1/users/me"));
        GatewayFilterChain chain = mock(GatewayFilterChain.class);
        when(chain.filter(exchange)).thenReturn(Mono.empty());

        filter.filter(exchange, chain).block();

        verify(chain).filter(exchange);
        assertThat(exchange.getResponse().getStatusCode()).isNull();
    }
}
