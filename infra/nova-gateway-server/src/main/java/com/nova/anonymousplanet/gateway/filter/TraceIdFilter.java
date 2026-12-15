package com.nova.anonymousplanet.gateway.filter;

import com.nova.anonymousplanet.core.constant.LogContextCode;
import com.nova.anonymousplanet.gateway.filter.order.FilterOrder;
import com.nova.anonymousplanet.gateway.util.LogContextUtils;
import io.micrometer.tracing.Span;
import io.micrometer.tracing.handler.TracingObservationHandler.TracingContext;
import org.springframework.core.Ordered;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.observation.ServerRequestObservationContext;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

import java.util.Optional;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.gateway.filter
 * fileName : TraceIdFilter
 * author : Jinhong Min
 * date : 2025-12-02
 * description :
 * 현재 요청의 traceId·spanId를 게이트웨이의 로그(Reactor Context → MDC)와 오류 응답에서 쓰도록 넘긴다.
 * - 번호는 직접 만들지 않는다. Micrometer Tracing이 모든 필터보다 먼저 추적을 시작한다.
 * - 클라이언트가 보낸 X-Trace-Id는 쓰지 않고 현재 추적 번호로 덮어쓴다.
 * - 하위 서비스에는 Spring Cloud Gateway가 표준 헤더 traceparent로 추적을 이어 준다.
 * - WebFilter는 GlobalFilter보다 무조건 우선 실행된다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2025-12-02      Jinhong Min      최초 생성
 * 2026-12-15      Jinhong Min      번호 생성 제거, Micrometer Tracing의 현재 추적 번호 사용
 * ==============================================
 */
@Component
public class TraceIdFilter implements WebFilter, Ordered {

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        Span span = currentSpan(exchange).orElse(null);
        String traceId = span == null ? null : span.context().traceId();
        String spanId = span == null ? null : span.context().spanId();

        // 1. Exchange Attributes에 저장하여 Gateway 내부(오류 응답 등)에서 공유
        if (span != null) {
            exchange.getAttributes().put(LogContextCode.TRACE_ID.getMdcKey(), traceId);
            exchange.getAttributes().put(LogContextCode.SPAN_ID.getMdcKey(), spanId);
        }

        // 2. 클라이언트가 보낸 값은 버리고 현재 추적 번호로 바꾼다
        ServerHttpRequest mutated = exchange.getRequest().mutate()
                .headers(headers -> {
                    headers.remove(LogContextCode.TRACE_ID.getHeaderKey());
                    headers.remove(LogContextCode.SPAN_ID.getHeaderKey());
                    if (span != null) {
                        headers.set(LogContextCode.TRACE_ID.getHeaderKey(), traceId);
                        headers.set(LogContextCode.SPAN_ID.getHeaderKey(), spanId);
                    }
                })
                .build();

        // 3. 컨텍스트 전파 및 체인 실행
        return chain.filter(exchange.mutate().request(mutated).build())
                .contextWrite(LogContextUtils.populateContext(mutated));
    }

    private static Optional<Span> currentSpan(ServerWebExchange exchange) {
        return ServerRequestObservationContext.findCurrent(exchange.getAttributes())
                .map(context -> (TracingContext) context.get(TracingContext.class))
                .map(TracingContext::getSpan);
    }

    @Override
    public int getOrder() {
        return FilterOrder.TRACE_ID;
    }
}
