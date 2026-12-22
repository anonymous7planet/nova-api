package com.nova.anonymousplanet.gateway.configuration;

import com.nova.anonymousplanet.gateway.configuration.properties.NovaCorsProperties;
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

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 게이트웨이 CORS 설정 검증.
 * 브라우저가 보내는 사전 확인 요청(OPTIONS + Access-Control-Request-Method)과 실제 요청을 흉내 내서,
 * 설정(nova.cors)에 적은 주소·메서드만 통과하고 나머지는 403으로 막는지 확인한다.
 */
class CorsCustomConfigurationTest {

    private static final String FRONT = "http://localhost:3000";

    private static CorsWebFilter filter(List<String> origins, boolean allowCredentials) {
        return new CorsWebFilter(new CorsCustomConfiguration().corsCustomConfig(new NovaCorsProperties(origins, allowCredentials)));
    }

    private static MockServerWebExchange run(CorsWebFilter filter, MockServerHttpRequest request) {
        MockServerWebExchange exchange = MockServerWebExchange.from(request);
        WebFilterChain chain = ex -> Mono.empty();
        filter.filter(exchange, chain).block();
        return exchange;
    }

    private static MockServerWebExchange preflight(CorsWebFilter filter, String origin, String method) {
        return run(filter, MockServerHttpRequest.options("http://localhost:8080/api/auth/v1/sample")
                .header(HttpHeaders.ORIGIN, origin)
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, method)
                .build());
    }

    @ParameterizedTest
    @ValueSource(strings = {"GET", "POST", "PUT", "PATCH", "DELETE"})
    @DisplayName("허용한 주소에서 허용한 메서드(PATCH 포함)의 사전 확인 요청은 통과한다")
    void allowedMethods(String method) {
        MockServerWebExchange exchange = preflight(filter(List.of(FRONT), false), FRONT, method);

        assertThat(exchange.getResponse().getStatusCode()).isNotEqualTo(HttpStatus.FORBIDDEN);
        assertThat(exchange.getResponse().getHeaders().getAccessControlAllowOrigin()).isEqualTo(FRONT);
        assertThat(exchange.getResponse().getHeaders().getAccessControlAllowMethods()).contains(HttpMethod.valueOf(method));
    }

    @Test
    @DisplayName("허용하지 않은 메서드(TRACE)의 사전 확인 요청은 403으로 막는다")
    void rejectedMethod() {
        MockServerWebExchange exchange = preflight(filter(List.of(FRONT), false), FRONT, "TRACE");

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    @DisplayName("목록에 없는 주소는 사전 확인 요청과 실제 요청 모두 403으로 막는다")
    void unknownOriginRejected() {
        CorsWebFilter filter = filter(List.of(FRONT), false);

        assertThat(preflight(filter, "https://evil.example", "POST").getResponse().getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        MockServerWebExchange actual = run(filter, MockServerHttpRequest.post("http://localhost:8080/api/auth/v1/login")
                .header(HttpHeaders.ORIGIN, "https://evil.example").build());
        assertThat(actual.getResponse().getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    @DisplayName("목록이 비면 다른 주소는 모두 막고, 같은 주소 요청(Origin 이 게이트웨이와 같음)은 그대로 통과한다")
    void emptyListAllowsOnlySameOrigin() {
        CorsWebFilter filter = filter(List.of(), false);

        assertThat(preflight(filter, FRONT, "POST").getResponse().getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        MockServerWebExchange sameOrigin = run(filter, MockServerHttpRequest.post("http://localhost:8080/api/auth/v1/login")
                .header(HttpHeaders.ORIGIN, "http://localhost:8080").build());
        assertThat(sameOrigin.getResponse().getStatusCode()).isNull();
    }

    @Test
    @DisplayName("범위를 정한 패턴(https://*.nova.app)은 그 아래 주소만 허용한다")
    void pattern() {
        CorsWebFilter filter = filter(List.of("https://*.nova.app"), false);

        assertThat(preflight(filter, "https://admin.nova.app", "GET").getResponse().getHeaders().getAccessControlAllowOrigin())
                .isEqualTo("https://admin.nova.app");
        assertThat(preflight(filter, "https://nova.app.evil.example", "GET").getResponse().getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    @DisplayName("쿠키 허용은 설정을 따른다 (기본 false 면 Access-Control-Allow-Credentials 를 보내지 않는다)")
    void credentials() {
        assertThat(preflight(filter(List.of(FRONT), false), FRONT, "POST").getResponse().getHeaders().getAccessControlAllowCredentials()).isFalse();
        assertThat(preflight(filter(List.of(FRONT), true), FRONT, "POST").getResponse().getHeaders().getAccessControlAllowCredentials()).isTrue();
    }
}
