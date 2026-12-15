package com.nova.anonymousplanet.gateway.filter;

import com.nova.anonymousplanet.gateway.configuration.properties.NovaGatewayRateLimitProperties;
import com.nova.anonymousplanet.gateway.configuration.security.model.UserPrincipal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.ratelimit.RateLimiter;
import org.springframework.cloud.gateway.filter.ratelimit.RedisRateLimiter;
import org.springframework.cloud.gateway.support.ServerWebExchangeUtils;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import reactor.core.publisher.Mono;

import java.net.URI;
import java.time.Duration;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 요청 수 제한 필터: 무엇을 기준으로 세는지, 넘었을 때 어떻게 응답하는지 확인 (Redis 는 가짜)
 */
class RateLimitFilterTest {

    private static final String IP = "203.0.113.7";

    private final RedisRateLimiter limiter = mock(RedisRateLimiter.class);
    private final AtomicInteger passed = new AtomicInteger();
    private final GatewayFilterChain chain = exchange -> Mono.fromRunnable(passed::incrementAndGet);

    private RateLimitFilter filter(boolean enabled) {
        return new RateLimitFilter(limiter, new NovaGatewayRateLimitProperties(enabled,
                new NovaGatewayRateLimitProperties.Auth(List.of("/api/auth/v1/login", "/api/auth/v1/signup"), 10, 60),
                new NovaGatewayRateLimitProperties.Api(20, 1)));
    }

    private void limiterAnswers(boolean allowed) {
        when(limiter.isAllowed(anyString(), anyString())).thenReturn(Mono.just(new RateLimiter.Response(allowed, Map.of())));
    }

    /** 실제 게이트웨이처럼: 라우트 필터가 /api/{서비스} 를 자른 뒤이고, 원래 경로는 속성에 남아 있다 */
    private static MockServerWebExchange exchange(String originalPath) {
        URI original = URI.create("http://localhost" + originalPath);
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.post("/v1/stripped").build());
        exchange.getAttributes().put(ServerWebExchangeUtils.GATEWAY_ORIGINAL_REQUEST_URL_ATTR,
                new LinkedHashSet<>(List.of(original)));
        exchange.getAttributes().put(ClientIpResolveFilter.ATTRIBUTE, IP);
        return exchange;
    }

    private Mono<Void> asUser(Mono<Void> call) {
        UserPrincipal principal = new UserPrincipal(1L, "user-uuid", "ROLE_USER", "NORMAL", "device-1");
        return call.contextWrite(ReactiveSecurityContextHolder.withAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, List.of())));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/auth/v1/login", "/api/auth/v1/signup", "/api/auth/v1/%6Cogin"})
    @DisplayName("로그인·가입은 로그인한 상태여도 IP마다 센다 (경로를 인코딩해도 피할 수 없다)")
    void authPathsAreCountedByIp(String path) {
        limiterAnswers(true);

        asUser(filter(true).filter(exchange(path), chain)).block();

        verify(limiter).isAllowed("auth", "ip:" + IP);
        assertThat(passed).hasValue(1);
    }

    @Test
    @DisplayName("그 밖의 요청은 로그인한 사용자마다 센다")
    void apiIsCountedByUser() {
        limiterAnswers(true);

        asUser(filter(true).filter(exchange("/api/user/v1/me"), chain)).block();

        verify(limiter).isAllowed("api", "user:user-uuid");
        assertThat(passed).hasValue(1);
    }

    @Test
    @DisplayName("로그인하지 않은 그 밖의 요청은 IP마다 센다")
    void anonymousApiIsCountedByIp() {
        limiterAnswers(true);

        filter(true).filter(exchange("/api/auth/v1/token/refresh"), chain).block();

        verify(limiter).isAllowed("api", "ip:" + IP);
        assertThat(passed).hasValue(1);
    }

    @Test
    @DisplayName("횟수를 넘으면 서비스로 보내지 않고 429, Retry-After, 공통 오류 형식으로 응답한다")
    void rejectsWhenExceeded() {
        limiterAnswers(false);
        MockServerWebExchange exchange = exchange("/api/auth/v1/login");

        filter(true).filter(exchange, chain).block();

        assertThat(passed).hasValue(0);
        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
        assertThat(exchange.getResponse().getHeaders().getFirst("Retry-After")).isEqualTo("6");
        assertThat(exchange.getResponse().getBodyAsString().block()).contains("COMMON-429-00");
    }

    @Test
    @DisplayName("Redis 가 오류를 내면 막지 않고 통과시킨다")
    void passesWhenRedisFails() {
        when(limiter.isAllowed(anyString(), anyString())).thenReturn(Mono.error(new IllegalStateException("redis down")));

        filter(true).filter(exchange("/api/auth/v1/login"), chain).block();

        assertThat(passed).hasValue(1);
    }

    @Test
    @DisplayName("Redis 가 응답하지 않으면 1초만 기다리고 통과시킨다")
    void passesWhenRedisHangs() {
        when(limiter.isAllowed(anyString(), anyString())).thenReturn(Mono.never());

        filter(true).filter(exchange("/api/auth/v1/login"), chain).block(Duration.ofSeconds(5));

        assertThat(passed).hasValue(1);
    }

    @Test
    @DisplayName("서비스 쪽 오류는 Redis 오류로 착각해 다시 보내지 않는다")
    void downstreamErrorIsNotRetried() {
        limiterAnswers(true);
        GatewayFilterChain failing = exchange -> Mono.defer(() -> {
            passed.incrementAndGet();
            return Mono.error(new IllegalStateException("service error"));
        });

        assertThatThrownBy(() -> filter(true).filter(exchange("/api/user/v1/me"), failing).block())
                .hasMessage("service error");

        assertThat(passed).hasValue(1);
    }

    @Test
    @DisplayName("enabled: false 면 세지 않는다")
    void disabled() {
        filter(false).filter(exchange("/api/auth/v1/login"), chain).block();

        verifyNoInteractions(limiter);
        assertThat(passed).hasValue(1);
    }
}
