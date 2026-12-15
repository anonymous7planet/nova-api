package com.nova.anonymousplanet.gateway.filter;

import com.nova.anonymousplanet.core.constant.error.CommonErrorCode;
import com.nova.anonymousplanet.gateway.configuration.RateLimitConfiguration;
import com.nova.anonymousplanet.gateway.configuration.properties.NovaGatewayRateLimitProperties;
import com.nova.anonymousplanet.gateway.configuration.security.model.UserPrincipal;
import com.nova.anonymousplanet.gateway.filter.order.FilterOrder;
import com.nova.anonymousplanet.gateway.util.NovaGatewayResponseUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.cloud.gateway.filter.ratelimit.RedisRateLimiter;
import org.springframework.cloud.gateway.support.ServerWebExchangeUtils;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.http.server.PathContainer;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.util.pattern.PathPattern;
import org.springframework.web.util.pattern.PathPatternParser;
import reactor.core.publisher.Mono;

import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.Set;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.gateway.filter
 * fileName : RateLimitFilter
 * author : Jinhong Min
 * date : 2026-12-15
 * description :
 * 요청 수 제한. 정해진 횟수를 넘으면 서비스로 보내지 않고 429 를 공통 오류 형식으로 응답한다.
 * - 로그인·가입(auth): IP마다 센다. 로그인한 상태여도 IP 기준이다.
 * - 그 밖의 요청(api): 로그인한 요청은 사용자마다, 아니면 IP마다 센다.
 * - Redis 가 고장 나거나 느리면 제한하지 않고 통과시킨다 (제한 기능 때문에 전체 서비스가 멈추지 않도록).
 * - 표준 RequestRateLimiter 필터는 본문 없는 429 를 보내므로, 계산만 표준 RedisRateLimiter 에 맡기고 응답은 여기서 만든다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-15      Jinhong Min      최초 생성
 * ==============================================
 */
@Slf4j
@Component
public class RateLimitFilter implements GlobalFilter, Ordered {

    /** Redis 응답을 기다리는 최대 시간. 넘으면 통과시킨다 */
    static final Duration REDIS_TIMEOUT = Duration.ofSeconds(1);

    private final RedisRateLimiter rateLimiter;
    private final NovaGatewayRateLimitProperties properties;
    private final List<PathPattern> authPaths;

    public RateLimitFilter(RedisRateLimiter rateLimiter, NovaGatewayRateLimitProperties properties) {
        this.rateLimiter = rateLimiter;
        this.properties = properties;
        this.authPaths = properties.auth().paths().stream().map(PathPatternParser.defaultInstance::parse).toList();
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        if (!properties.enabled()) {
            return chain.filter(exchange);
        }
        if (isAuthPath(exchange)) {
            return check(exchange, chain, RateLimitConfiguration.AUTH, ipKey(exchange),
                    retryAfterSeconds(properties.auth().requests(), properties.auth().seconds()));
        }
        return apiKey(exchange).flatMap(key -> check(exchange, chain, RateLimitConfiguration.API, key,
                retryAfterSeconds(properties.api().requests(), properties.api().seconds())));
    }

    private Mono<Void> check(ServerWebExchange exchange, GatewayFilterChain chain, String limitName, String key, long retryAfter) {
        // 허용 여부를 먼저 확정한 뒤 다음 단계를 한 번만 실행한다 (서비스 오류가 Redis 오류로 처리되지 않도록)
        return rateLimiter.isAllowed(limitName, key)
                .map(response -> response.isAllowed())
                .timeout(REDIS_TIMEOUT)
                .onErrorResume(e -> {
                    log.warn("[RateLimitFilter] 요청 수를 확인하지 못해 통과시킵니다. cause={}", e.toString());
                    return Mono.just(true);
                })
                .flatMap(allowed -> {
                    if (allowed) {
                        return chain.filter(exchange);
                    }
                    log.warn("[RateLimitFilter] 요청 수 제한 초과. limit={}, key={}", limitName, key);
                    exchange.getResponse().getHeaders().set(HttpHeaders.RETRY_AFTER, String.valueOf(retryAfter));
                    return NovaGatewayResponseUtils.sendError(exchange, CommonErrorCode.TOO_MANY_REQUESTS, null);
                });
    }

    /** 라우트 필터가 경로를 자르기 전의 원래 경로로 비교한다. 퍼센트 인코딩(%6Cogin)으로 바꿔 써도 같은 경로로 본다 */
    private boolean isAuthPath(ServerWebExchange exchange) {
        Set<URI> originalUris = exchange.getAttribute(ServerWebExchangeUtils.GATEWAY_ORIGINAL_REQUEST_URL_ATTR);
        URI uri = originalUris != null && !originalUris.isEmpty()
                ? originalUris.iterator().next() : exchange.getRequest().getURI();
        PathContainer path = PathContainer.parsePath(uri.getRawPath());
        return authPaths.stream().anyMatch(pattern -> pattern.matches(path));
    }

    private static Mono<String> apiKey(ServerWebExchange exchange) {
        return ReactiveSecurityContextHolder.getContext()
                .mapNotNull(SecurityContext::getAuthentication)
                .filter(Authentication::isAuthenticated)
                .mapNotNull(Authentication::getPrincipal)
                .ofType(UserPrincipal.class)
                .map(principal -> "user:" + principal.uuid())
                .defaultIfEmpty(ipKey(exchange));
    }

    private static String ipKey(ServerWebExchange exchange) {
        return "ip:" + ClientIpResolveFilter.clientIp(exchange);
    }

    /** 요청 한 번만큼의 토큰이 다시 채워지는 시간(초, 올림) */
    static long retryAfterSeconds(int requests, int seconds) {
        return Math.ceilDiv(seconds, requests);
    }

    @Override
    public int getOrder() {
        return FilterOrder.RATE_LIMIT;
    }
}
