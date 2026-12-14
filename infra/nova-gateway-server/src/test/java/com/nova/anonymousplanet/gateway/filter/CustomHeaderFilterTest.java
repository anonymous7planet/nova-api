package com.nova.anonymousplanet.gateway.filter;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.route.Route;
import org.springframework.cloud.gateway.support.ServerWebExchangeUtils;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.gateway.filter
 * fileName : CustomHeaderFilterTest
 * author : Jinhong Min
 * date : 2026-12-12
 * description :
 * 앱 식별 키(X-Nova-Secret) 검사 검증
 * - 설정이 없으면 게이트웨이가 시작하지 않는다 (예전 기본값 aaa 제거)
 * - 키가 없거나 틀리면 403, 맞으면 통과
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-12      Jinhong Min      최초 생성
 * ==============================================
 */
class CustomHeaderFilterTest {

    private final CustomHeaderFilter filter = new CustomHeaderFilter("test-app-key");

    @Test
    @DisplayName("설정(nova.security.client-header-value)이 없으면 만들 수 없다")
    void failsWithoutSetting() {
        assertThatThrownBy(() -> new CustomHeaderFilter(""))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("nova.security.client-header-value");
    }

    @Test
    @DisplayName("키가 맞으면 다음 단계로 넘긴다")
    void passesWithCorrectKey() {
        AtomicBoolean passed = new AtomicBoolean();
        MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/api/test").header("X-Nova-Secret", "test-app-key"));

        filter.filter(exchange, ex -> {
            passed.set(true);
            return Mono.empty();
        }).block();

        assertThat(passed).isTrue();
    }

    @Test
    @DisplayName("키가 없거나 틀리면(예전 기본값 aaa 포함) 403으로 막는다")
    void rejectsMissingOrWrongKey() {
        for (MockServerHttpRequest request : new MockServerHttpRequest[]{
                MockServerHttpRequest.get("/api/test").build(),
                MockServerHttpRequest.get("/api/test").header("X-Nova-Secret", "aaa").build()}) {
            AtomicBoolean passed = new AtomicBoolean();
            MockServerWebExchange exchange = MockServerWebExchange.from(request);

            filter.filter(exchange, ex -> {
                passed.set(true);
                return Mono.empty();
            }).block();

            assertThat(passed).isFalse();
            assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        }
    }

    private static MockServerWebExchange onRoute(String routeId) {
        MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/nova-auth-service/v3/api-docs"));
        Route route = Route.async().id(routeId).uri("lb://NOVA-AUTH-SERVICE").predicate(ex -> true).build();
        exchange.getAttributes().put(ServerWebExchangeUtils.GATEWAY_ROUTE_ATTR, route);
        return exchange;
    }

    @Test
    @DisplayName("Swagger 문서 라우트(*-api-docs)는 X-Nova-Secret 없이도 넘긴다 (브라우저 Swagger 화면)")
    void skipsSwaggerDocsRoute() {
        AtomicBoolean passed = new AtomicBoolean();

        filter.filter(onRoute("auth-api-docs"), ex -> {
            passed.set(true);
            return Mono.empty();
        }).block();

        assertThat(passed).isTrue();
    }

    @Test
    @DisplayName("일반 라우트는 X-Nova-Secret 이 없으면 그대로 403")
    void normalRouteStillChecked() {
        MockServerWebExchange exchange = onRoute("auth-service");

        filter.filter(exchange, ex -> Mono.empty()).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }
}
