package com.nova.anonymousplanet.gateway.filter;

import com.nova.anonymousplanet.core.constant.LogContextCode;
import com.nova.anonymousplanet.core.constant.error.CommonErrorCode;
import com.nova.anonymousplanet.core.util.SecretUtils;
import com.nova.anonymousplanet.gateway.configuration.GatewayRouteConfiguration;
import com.nova.anonymousplanet.gateway.filter.order.FilterOrder;
import com.nova.anonymousplanet.gateway.util.NovaGatewayResponseUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.cloud.gateway.route.Route;
import org.springframework.cloud.gateway.support.ServerWebExchangeUtils;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.gateway.filter
 * fileName : CustomHeaderWebFilter
 * author : Jinhong Min
 * date : 2026-03-15
 * description :
 * X-Nova-Secret 확인: 우리 앱에서 온 요청인지 구분하는 "이름표"다.
 * - 앱 안에 들어가는 값이라 누구나 꺼낼 수 있다. 보안 장치가 아니다 (인증·권한은 JWT 가 맡는다).
 * - 잘못된 클라이언트·봇의 무분별한 호출을 거르는 1차 구분용으로만 쓴다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-03-15      Jinhong Min      최초 생성
 * 2026-12-12      Jinhong Min      기본값(aaa) 제거: 설정이 없으면 시작 실패, 고정 시간 비교
 * 2026-12-14      Jinhong Min      역할 설명 보강 (앱 구분용, 보안 장치 아님)
 * 2026-12-14      Jinhong Min      Swagger 문서 라우트(*-api-docs)는 검사 제외 (브라우저가 이 헤더를 보내지 않음)
 * ==============================================
 */
@Slf4j
@Component
public class CustomHeaderFilter implements GlobalFilter, Ordered {

    /** 앱 구분 값 (X-Nova-Secret). 기본값 없음: 설정이 없으면 게이트웨이가 시작하지 않는다 */
    private final String expectedHeaderValue;

    public CustomHeaderFilter(@Value("${nova.security.client-header-value:}") String expectedHeaderValue) {
        this.expectedHeaderValue = SecretUtils.require(expectedHeaderValue, "nova.security.client-header-value");
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        // 0. Swagger 문서 라우트(local·dev 에만 있음): 브라우저 Swagger 화면은 이 헤더를 보내지 않는다. 대신 서비스가 Swagger 키를 확인한다
        Route route = exchange.getAttribute(ServerWebExchangeUtils.GATEWAY_ROUTE_ATTR);
        if (route != null && route.getId().endsWith(GatewayRouteConfiguration.SWAGGER_ROUTE_SUFFIX)) {
            return chain.filter(exchange);
        }

        String clientHeader = exchange.getRequest().getHeaders().getFirst(LogContextCode.NOVA_SECRET.getHeaderKey());

        // 1. 헤더 검증: 없거나 값이 틀리면 즉시 차단
        if (!SecretUtils.matches(expectedHeaderValue, clientHeader)) {
            // 원인은 개발자만 알면 되므로 응답이 아니라 로그에 남긴다 (헤더 값은 남기지 않는다)
            log.warn("X-Nova-Secret 헤더가 {} path={}", clientHeader == null ? "없음" : "틀림", exchange.getRequest().getPath());
            return NovaGatewayResponseUtils.sendError(exchange, CommonErrorCode.FORBIDDEN);
        }

        // 2. 검증 성공 시 다음 필터(JWT 필터 등)로 진행
        return chain.filter(exchange);

    }

    @Override
    public int getOrder() {
        return FilterOrder.CUSTOM_HEADER;
    }
}
