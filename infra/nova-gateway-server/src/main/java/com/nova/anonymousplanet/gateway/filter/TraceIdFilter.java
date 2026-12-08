package com.nova.anonymousplanet.gateway.filter;

import com.nova.anonymousplanet.core.constant.LogContextCode;
import com.nova.anonymousplanet.core.util.UUIDUtils;
import com.nova.anonymousplanet.gateway.filter.order.FilterOrder;
import com.nova.anonymousplanet.gateway.util.LogContextUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

import java.util.UUID;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.gateway.filter
 * fileName : TraceIdFilter
 * author : Jinhong Min
 * date : 2025-12-02
 * description :
 * TraceRequestFilter
 * - X-Trace-Id, X-Span-Id 를 생성 및 주입
 * - traceId: 이미 헤더가 존재하면 재사용, 없으면 신규 발급 (요청 전체에서 동일)
 * - spanId: Gateway 구간의 ID로 항상 신규 발급 (하위 서비스는 각자 새로 발급)
 * - MDC에 넣는 작업은 Gateway에서는 하지 않음(reactive 환경, 필요 시 ReactorContext 사용)
 * - WebFilter는 GlobalFilter보다 무조건 우선 실행된다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2025-12-02      Jinhong Min      최초 생성
 * ==============================================
 */
@Slf4j
@Component
public class TraceIdFilter implements WebFilter, Ordered {

    private final String serviceName;

    public TraceIdFilter(@Value("${spring.application.name}") String serviceName) {
        this.serviceName = serviceName;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();

        // 1. TraceId 추출 또는 생성
        String traceId = request.getHeaders().getFirst(LogContextCode.TRACE_ID.getHeaderKey());
        if (traceId == null || traceId.isBlank()) {
            traceId = UUID.randomUUID().toString();
            log.debug("[TraceIdFilter] Generated new TraceId={}", traceId);
        } else {
            log.debug("[TraceFilter] Reusing TraceId={}", traceId);
        }

        // 2. Gateway 구간의 SpanId 생성 (서비스명 Prefix 포함)
        String spanId = UUIDUtils.generateWithPrefix(serviceName);

        // 3. [중요] Exchange Attributes에 저장하여 Gateway 내부 전역에서 공유
        exchange.getAttributes().put(LogContextCode.TRACE_ID.getMdcKey(), traceId);
        exchange.getAttributes().put(LogContextCode.SPAN_ID.getMdcKey(), spanId);

        // 4. 내부 서비스 전파를 위한 Mutated Request 생성
        ServerHttpRequest mutated = request.mutate()
                .header(LogContextCode.TRACE_ID.getHeaderKey(), traceId)
                .header(LogContextCode.SPAN_ID.getHeaderKey(), spanId)
                .build();

        // 5. 컨텍스트 전파 및 체인 실행
        return chain.filter(exchange.mutate().request(mutated).build())
                .contextWrite(LogContextUtils.populateContext(mutated));
    }

    @Override
    public int getOrder() {
        return FilterOrder.TRACE_ID;
    }
}
