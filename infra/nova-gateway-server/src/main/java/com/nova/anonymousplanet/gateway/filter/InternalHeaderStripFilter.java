package com.nova.anonymousplanet.gateway.filter;

import com.nova.anonymousplanet.core.constant.LogContextCode;
import com.nova.anonymousplanet.gateway.filter.order.FilterOrder;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.gateway.filter
 * fileName : InternalHeaderStripFilter
 * author : Jinhong Min
 * date : 2026-12-12
 * description :
 * 클라이언트가 보낸 "게이트웨이 전용 헤더"를 요청 맨 앞에서 지운다.
 * - 이 헤더들은 게이트웨이가 직접 만들어 하위 서비스에 넘기는 값이다 (사용자 정보, 게이트웨이 시크릿, IP 등).
 * - 지우지 않으면 클라이언트가 X-User-Id 등을 넣어 다른 사용자인 척할 수 있다.
 *   (게이트웨이는 값을 덮어쓰지 않고 추가하므로, 로그인한 요청에서도 클라이언트 값이 먼저 읽힐 수 있었다)
 * - 모든 필터(TraceIdFilter, Spring Security 포함)보다 먼저 실행된다.
 * - 추적 헤더는 표준 traceparent 하나만 쓴다. 다른 형식(b3)과 부가 값(baggage)은 서비스로 넘기지 않는다.
 * - X-Trace-Id 는 여기서 지우지 않고 TraceIdFilter가 현재 추적 번호로 덮어쓴다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-12      Jinhong Min      최초 생성
 * 2026-12-15      Jinhong Min      b3·baggage 추적 헤더 제거 추가
 * ==============================================
 */
@Slf4j
@Component
public class InternalHeaderStripFilter implements WebFilter, Ordered {

    /** 게이트웨이만 넣을 수 있는 헤더 */
    static final List<String> INTERNAL_HEADERS = List.of(
            LogContextCode.USER_ID.getHeaderKey(),
            LogContextCode.USER_UUID.getHeaderKey(),
            LogContextCode.USER_ROLE.getHeaderKey(),
            LogContextCode.USER_STATUS.getHeaderKey(),
            LogContextCode.GATEWAY_SECRET.getHeaderKey(),
            LogContextCode.CLIENT_IP.getHeaderKey(),
            LogContextCode.REQUEST_PATH.getHeaderKey(),
            LogContextCode.SPAN_ID.getHeaderKey(),
            LogContextCode.SERVICE_NAME.getHeaderKey(),
            "baggage", "b3", "X-B3-TraceId", "X-B3-SpanId", "X-B3-ParentSpanId", "X-B3-Sampled", "X-B3-Flags"
    );

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        HttpHeaders headers = exchange.getRequest().getHeaders();
        List<String> found = INTERNAL_HEADERS.stream().filter(headers::containsHeader).toList();
        if (found.isEmpty()) {
            return chain.filter(exchange);
        }

        // 값은 남기지 않는다 (시크릿이 들어 있을 수 있음)
        log.warn("[InternalHeaderStripFilter] 클라이언트가 보낸 게이트웨이 전용 헤더를 지웠습니다. headers={}, path={}",
                found, exchange.getRequest().getPath().value());

        ServerHttpRequest stripped = exchange.getRequest().mutate()
                .headers(h -> found.forEach(h::remove))
                .build();
        return chain.filter(exchange.mutate().request(stripped).build());
    }

    @Override
    public int getOrder() {
        return FilterOrder.STRIP_INTERNAL_HEADERS;
    }
}
