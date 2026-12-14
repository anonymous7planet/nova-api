package com.nova.anonymousplanet.gateway.filter;

import com.nova.anonymousplanet.core.constant.LogContextCode;
import com.nova.anonymousplanet.gateway.configuration.properties.NovaGatewayNetworkProperties;
import com.nova.anonymousplanet.gateway.filter.order.FilterOrder;
import com.nova.anonymousplanet.gateway.util.ClientIpResolver;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.gateway.filter
 * fileName : ClientIpResolveFilter
 * author : Jinhong Min
 * date : 2026-12-14
 * description :
 * 요청 초반에 클라이언트 IP를 한 번 정해 exchange 속성("clientIp")에 넣는다.
 * - 로그(ReactiveMdcWebFilter)와 하위 서비스로 보내는 X-Client-IP(UserHeaderFilter)가 모두 이 값을 쓴다.
 * - 계산 규칙은 {@link ClientIpResolver} (믿을 수 있는 프록시가 붙인 X-Forwarded-For 만 신뢰).
 * - 로그 필터보다 먼저 돌아야 하므로 내부 헤더 제거·trace id 다음 순서다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-14      Jinhong Min      최초 생성
 * ==============================================
 */
@Component
public class ClientIpResolveFilter implements WebFilter, Ordered {

    public static final String ATTRIBUTE = LogContextCode.CLIENT_IP.getMdcKey();
    private static final String X_FORWARDED_FOR = "X-Forwarded-For";

    private final ClientIpResolver resolver;

    public ClientIpResolveFilter(NovaGatewayNetworkProperties properties) {
        this.resolver = new ClientIpResolver(properties.trustedProxies());
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        HttpHeaders headers = exchange.getRequest().getHeaders();
        List<String> forwardedFor = headers.getValuesAsList(X_FORWARDED_FOR);
        String clientIp = resolver.resolve(exchange.getRequest().getRemoteAddress(), forwardedFor);
        exchange.getAttributes().put(ATTRIBUTE, clientIp);
        return chain.filter(exchange);
    }

    /** 다른 필터에서 정해 둔 클라이언트 IP를 꺼낸다 */
    public static String clientIp(ServerWebExchange exchange) {
        Object value = exchange.getAttribute(ATTRIBUTE);
        return value != null ? value.toString() : ClientIpResolver.UNKNOWN;
    }

    @Override
    public int getOrder() {
        return FilterOrder.CLIENT_IP_RESOLVE;
    }
}
