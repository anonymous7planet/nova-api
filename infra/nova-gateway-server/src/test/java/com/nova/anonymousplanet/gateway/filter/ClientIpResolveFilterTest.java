package com.nova.anonymousplanet.gateway.filter;

import com.nova.anonymousplanet.gateway.configuration.properties.NovaGatewayNetworkProperties;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

import java.net.InetSocketAddress;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 클라이언트 IP를 요청 초반에 정해 exchange 속성에 넣는지 검증
 */
class ClientIpResolveFilterTest {

    private final WebFilterChain chain = exchange -> Mono.empty();

    private static MockServerWebExchange exchange(String peer, String forwardedFor) {
        MockServerHttpRequest.BaseBuilder<?> builder = MockServerHttpRequest.get("/api/auth/v1/me")
                .remoteAddress(new InetSocketAddress(peer, 40000));
        if (forwardedFor != null) {
            builder.header("X-Forwarded-For", forwardedFor);
        }
        return MockServerWebExchange.from(builder);
    }

    @Test
    @DisplayName("프록시 설정이 없으면 클라이언트가 보낸 X-Forwarded-For 를 무시한다")
    void ignoresSpoofedHeader() {
        ClientIpResolveFilter filter = new ClientIpResolveFilter(new NovaGatewayNetworkProperties(List.of()));
        MockServerWebExchange exchange = exchange("203.0.113.10", "1.2.3.4");

        filter.filter(exchange, chain).block();

        assertThat(ClientIpResolveFilter.clientIp(exchange)).isEqualTo("203.0.113.10");
        assertThat(exchange.<String>getAttribute("clientIp")).isEqualTo("203.0.113.10"); // 로그 MDC 가 읽는 이름
    }

    @Test
    @DisplayName("믿을 수 있는 로드밸런서를 거치면 로드밸런서가 붙인 IP를 쓴다")
    void usesProxyAppendedIp() {
        ClientIpResolveFilter filter = new ClientIpResolveFilter(new NovaGatewayNetworkProperties(List.of("10.0.0.0/8")));
        MockServerWebExchange exchange = exchange("10.0.1.5", "1.2.3.4, 198.51.100.7");

        filter.filter(exchange, chain).block();

        assertThat(ClientIpResolveFilter.clientIp(exchange)).isEqualTo("198.51.100.7");
    }
}
