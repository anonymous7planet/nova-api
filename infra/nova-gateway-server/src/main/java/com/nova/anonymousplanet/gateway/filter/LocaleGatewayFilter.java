package com.nova.anonymousplanet.gateway.filter;

import com.nova.anonymousplanet.core.constant.LogContextCode;
import com.nova.anonymousplanet.core.i18n.NovaLocales;
import com.nova.anonymousplanet.gateway.filter.order.FilterOrder;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;


/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.gateway.filter
 * fileName : LocaleGatewayFilter
 * author : Jinhong Min
 * date : 2025-12-04
 * description :
 * 요청 언어 결정: 클라이언트의 Accept-Language 에서 지원 언어(ko·en·ja·zh) 하나를 고른다. 없으면 한국어 ({@link NovaLocales})
 * 고른 언어를 Accept-Language 헤더에 다시 넣어 하위 서비스에 넘긴다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2025-12-04      Jinhong Min      최초 생성
 * 2026-12-11      Jinhong Min      Accept-Language 하나로 통일, 지원 언어로 맞추고 기본 언어는 한국어로 고정
 * ==============================================
 */

@Slf4j
@Component
public class LocaleGatewayFilter implements GlobalFilter, Ordered {

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String requested = request.getHeaders().getFirst(LogContextCode.ACCEPT_LANGUAGE.getHeaderKey());
        String language = NovaLocales.resolve(requested).toLanguageTag();

        log.debug("[LocaleGatewayFilter] Accept-Language={} -> {}", requested, language);

        // 하위 서비스에는 지원 언어 하나만 넘긴다 (서비스는 이 값을 그대로 쓴다)
        ServerHttpRequest mutated = request.mutate()
                .headers(headers -> headers.set(LogContextCode.ACCEPT_LANGUAGE.getHeaderKey(), language))
                .build();
        return chain.filter(exchange.mutate().request(mutated).build());
    }

    @Override
    public int getOrder() {
        return FilterOrder.LOCALE;
    }
}
