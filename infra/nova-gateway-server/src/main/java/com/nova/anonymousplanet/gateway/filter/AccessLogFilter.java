package com.nova.anonymousplanet.gateway.filter;

import com.nova.anonymousplanet.core.constant.LogContextCode;
import com.nova.anonymousplanet.gateway.filter.order.FilterOrder;
import net.logstash.logback.argument.StructuredArguments;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.gateway.filter
 * fileName : AccessLogFilter
 * author : Jinhong Min
 * date : 2026-01-26
 * description : 게이트웨이 접속 기록 (요청 한 건에 한 줄)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-01-26      Jinhong Min      최초 생성
 * ==============================================
 */
@Component
public class AccessLogFilter implements GlobalFilter, Ordered {
    private static final Logger accessLog = LoggerFactory.getLogger("access.log");

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {

        Instant start = Instant.now();

        return chain.filter(exchange)
                .doOnEach(signal -> {
                    if (signal.isOnComplete()) {
                        logAccess(exchange, start);
                    }
                });
    }

    /** 주소의 검색 조건(query)은 남기지 않는다: 관리자 검색의 이름·닉네임처럼 개인정보가 들어 있다 */
    private void logAccess(ServerWebExchange exchange, Instant start) {
        long duration = Duration.between(start, Instant.now()).toMillis();

        ServerHttpRequest request = exchange.getRequest();
        HttpStatusCode statusCode = exchange.getResponse().getStatusCode();
        int status = statusCode != null ? statusCode.value() : 0;
        String method = request.getMethod().name();
        String path = request.getURI().getPath();

        Map<String, Object> logMap = new LinkedHashMap<>();
        logMap.put("traceId", MDC.get(LogContextCode.TRACE_ID.getMdcKey()));
        logMap.put("method", method);
        logMap.put("path", path);
        logMap.put("status", status);
        logMap.put("duration", duration);
        logMap.put("clientIp", MDC.get(LogContextCode.CLIENT_IP.getMdcKey()));
        logMap.put("userAgent", MDC.get(LogContextCode.USER_AGENT.getMdcKey()));
        logMap.put("logType", "access");

        accessLog.info("{} {} {} {}ms", method, path, status, duration, StructuredArguments.entries(logMap));
    }

    @Override
    public int getOrder() {
        return FilterOrder.ACCESS_LOG;
    }
}
