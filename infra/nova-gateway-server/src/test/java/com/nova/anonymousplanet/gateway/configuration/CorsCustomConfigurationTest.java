package com.nova.anonymousplanet.gateway.configuration;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.cors.reactive.CorsWebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 게이트웨이 CORS 설정 검증.
 * 브라우저가 보내는 사전 확인 요청(OPTIONS + Access-Control-Request-Method)을 흉내 내서,
 * 허용한 메서드는 통과하고 허용하지 않은 메서드는 403으로 막는지 확인한다.
 */
class CorsCustomConfigurationTest {

    private final CorsWebFilter corsWebFilter =
            new CorsWebFilter(new CorsCustomConfiguration().corsCustomConfig());

    private MockServerWebExchange preflight(String method) {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.options("http://localhost:8000/api/auth/v1/sample")
                        .header(HttpHeaders.ORIGIN, "http://localhost:3000")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, method)
                        .build());
        WebFilterChain chain = ex -> Mono.empty();
        corsWebFilter.filter(exchange, chain).block();
        return exchange;
    }

    @ParameterizedTest
    @ValueSource(strings = {"GET", "POST", "PUT", "PATCH", "DELETE"})
    @DisplayName("허용한 메서드(PATCH 포함)의 사전 확인 요청은 통과한다")
    void allowedMethods(String method) {
        MockServerWebExchange exchange = preflight(method);

        assertThat(exchange.getResponse().getStatusCode()).isNotEqualTo(HttpStatus.FORBIDDEN);
        assertThat(exchange.getResponse().getHeaders().getAccessControlAllowMethods())
                .contains(HttpMethod.valueOf(method));
    }

    @Test
    @DisplayName("허용하지 않은 메서드(TRACE)의 사전 확인 요청은 403으로 막는다")
    void rejectedMethod() {
        MockServerWebExchange exchange = preflight("TRACE");

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }
}
