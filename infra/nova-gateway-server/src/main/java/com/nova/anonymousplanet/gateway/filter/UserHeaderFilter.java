package com.nova.anonymousplanet.gateway.filter;

import com.nova.anonymousplanet.core.constant.LogContextCode;
import com.nova.anonymousplanet.gateway.configuration.security.model.UserPrincipal;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.cloud.gateway.support.ServerWebExchangeUtils;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import com.nova.anonymousplanet.gateway.filter.order.FilterOrder;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.net.URI;
import java.util.Optional;
import java.util.Set;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.gateway.filter
 * fileName : UserHeaderFilter
 * author : Jinhong Min
 * date : 2026-03-10
 * description :
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-03-10      Jinhong Min      최초 생성
 * 2026-12-12      Jinhong Min      헤더를 덮어쓰기(set)로 넣음, 로그인 요청이 두 번 처리되던 문제 수정
 * 2026-12-14      Jinhong Min      클라이언트 IP를 ClientIpResolveFilter 가 정한 값으로 사용 (X-Forwarded-For 첫 값 신뢰 제거)
 * ==============================================
 */
@Slf4j
@Component
public class UserHeaderFilter implements GlobalFilter, Ordered {
    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        // 1. 공통 정보 추출 (인증 여부와 상관없음)
        String originalUrl = getOriginalPath(exchange);
        String clientIp = ClientIpResolveFilter.clientIp(exchange);  // 요청 초반에 ClientIpResolveFilter 가 정한 값 (믿을 수 있는 프록시 기준)

        // 인증 정보를 먼저 Optional 로 확정한 뒤 다음 단계를 "한 번만" 실행한다.
        // (예전에는 chain.filter 가 빈 Mono 를 돌려주면 switchIfEmpty 가 다시 실행되어, 로그인 요청이 두 번 처리됐다)
        return ReactiveSecurityContextHolder.getContext()
                .map(SecurityContext::getAuthentication)
                .filter(Authentication::isAuthenticated)
                .filter(UsernamePasswordAuthenticationToken.class::isInstance)
                .map(auth -> auth.getPrincipal())
                .filter(UserPrincipal.class::isInstance)
                .map(principal -> Optional.of((UserPrincipal) principal))
                .defaultIfEmpty(Optional.empty())
                .flatMap(principal -> {
                    if (principal.isPresent()) {
                        log.info("[UserHeaderFilter] Authenticated User: {}, IP: {}", principal.get().userId(), clientIp);
                        return chain.filter(injectHeaders(exchange, principal.get(), originalUrl, clientIp));
                    }
                    log.debug("[UserHeaderFilter] Anonymous User, IP: {}", clientIp);
                    return chain.filter(injectCommonHeaders(exchange, originalUrl, clientIp));
                });
    }

    private String getOriginalPath(ServerWebExchange exchange) {
        Set<URI> originalUris = exchange.getAttribute(ServerWebExchangeUtils.GATEWAY_ORIGINAL_REQUEST_URL_ATTR);
        if (originalUris != null && !originalUris.isEmpty()) {
            // 첫 번째 값이 실제 클라이언트가 요청한 최초의 원본 URL입니다.
            return originalUris.iterator().next().getPath();
        }
        // 혹시 속성이 비어있다면 현재 요청의 경로를 사용
        return exchange.getRequest().getURI().getPath();
    }

    /**
     * 공통 헤더만 주입 (비로그인 사용자용)
     */
    private ServerWebExchange injectCommonHeaders(ServerWebExchange exchange, String requestPath, String clientIp) {
        return exchange.mutate()
                .request(r -> r.headers(h -> {
                    setIfPresent(h, LogContextCode.REQUEST_PATH, requestPath);
                    setIfPresent(h, LogContextCode.CLIENT_IP, clientIp);
                }))
                .build();
    }

    /**
     * 로그인 사용자 헤더 주입. add 가 아니라 set 으로 덮어써서 값이 하나만 가도록 한다.
     */
    private ServerWebExchange injectHeaders(ServerWebExchange exchange, UserPrincipal principal, String requestPath, String clientIp) {
        return exchange.mutate()
                .request(r -> r.headers(h -> {
                    setIfPresent(h, LogContextCode.USER_ID, String.valueOf(principal.userId()));
                    setIfPresent(h, LogContextCode.USER_UUID, principal.uuid());
                    setIfPresent(h, LogContextCode.USER_ROLE, principal.role());
                    setIfPresent(h, LogContextCode.USER_STATUS, principal.userStatus());
                    setIfPresent(h, LogContextCode.DEVICE_ID, principal.deviceId()); // 클라이언트가 보낸 값 대신 토큰의 기기 ID
                    setIfPresent(h, LogContextCode.REQUEST_PATH, requestPath);
                    setIfPresent(h, LogContextCode.CLIENT_IP, clientIp);
                }))
                .build();
    }

    /** 값이 있을 때만 덮어쓴다 (없으면 헤더를 넣지 않음) */
    private static void setIfPresent(HttpHeaders headers, LogContextCode code, String value) {
        if (value != null && !value.isBlank()) {
            headers.set(code.getHeaderKey(), value);
        }
    }

    @Override
    public int getOrder() {
        return FilterOrder.USER_HEADER;
    }
}
