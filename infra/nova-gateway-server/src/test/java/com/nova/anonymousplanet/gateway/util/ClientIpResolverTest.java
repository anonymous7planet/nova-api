package com.nova.anonymousplanet.gateway.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 믿을 수 있는 프록시 기준 클라이언트 IP 결정 검증
 */
class ClientIpResolverTest {

    private static InetSocketAddress peer(String ip) {
        return new InetSocketAddress(ip, 12345);
    }

    @Test
    @DisplayName("프록시 목록이 없으면 X-Forwarded-For 를 무시하고 실제 접속 IP를 쓴다 (위조 차단)")
    void ignoresForwardedForWithoutTrustedProxies() {
        ClientIpResolver resolver = new ClientIpResolver(List.of());

        assertThat(resolver.resolve(peer("203.0.113.10"), List.of("1.2.3.4"))).isEqualTo("203.0.113.10");
    }

    @Test
    @DisplayName("믿을 수 없는 곳에서 직접 온 요청은 X-Forwarded-For 를 무시한다")
    void ignoresForwardedForFromUntrustedPeer() {
        ClientIpResolver resolver = new ClientIpResolver(List.of("10.0.0.0/8"));

        assertThat(resolver.resolve(peer("203.0.113.10"), List.of("1.2.3.4"))).isEqualTo("203.0.113.10");
    }

    @Test
    @DisplayName("로드밸런서를 거친 요청은 로드밸런서가 붙인 IP(오른쪽)를 쓴다. 클라이언트가 앞에 적은 값은 무시")
    void usesRightmostUntrustedHop() {
        ClientIpResolver resolver = new ClientIpResolver(List.of("10.0.0.0/8"));

        // 클라이언트가 "6.6.6.6" 을 적어 보냄 → LB 가 실제 IP 198.51.100.7 을 덧붙임
        assertThat(resolver.resolve(peer("10.0.1.5"), List.of("6.6.6.6, 198.51.100.7"))).isEqualTo("198.51.100.7");
    }

    @Test
    @DisplayName("프록시가 여러 단계면 믿을 수 있는 프록시를 모두 건너뛴다")
    void skipsMultipleTrustedProxies() {
        ClientIpResolver resolver = new ClientIpResolver(List.of("10.0.0.0/8", "172.16.0.1"));

        assertThat(resolver.resolve(peer("10.0.1.5"), List.of("198.51.100.7", "172.16.0.1, 10.0.2.2")))
                .isEqualTo("198.51.100.7");
    }

    @Test
    @DisplayName("X-Forwarded-For 가 없으면 접속한 프록시 IP를 쓴다")
    void fallsBackToPeerWithoutHeader() {
        ClientIpResolver resolver = new ClientIpResolver(List.of("10.0.0.0/8"));

        assertThat(resolver.resolve(peer("10.0.1.5"), List.of())).isEqualTo("10.0.1.5");
    }

    @Test
    @DisplayName("IP 형식이 아닌 값이 끼어 있으면 그 왼쪽은 믿지 않는다")
    void stopsAtInvalidValue() {
        ClientIpResolver resolver = new ClientIpResolver(List.of("10.0.0.0/8"));

        assertThat(resolver.resolve(peer("10.0.1.5"), List.of("6.6.6.6, unknown, 10.0.3.3"))).isEqualTo("10.0.3.3");
    }

    @Test
    @DisplayName("IPv6 주소도 처리한다")
    void supportsIpv6() {
        ClientIpResolver resolver = new ClientIpResolver(List.of("::1"));

        assertThat(resolver.resolve(peer("::1"), List.of("2001:db8::7"))).isEqualTo("2001:db8::7");
    }

    @Test
    @DisplayName("접속 주소를 모르면 unknown")
    void unknownWithoutPeer() {
        assertThat(new ClientIpResolver(List.of()).resolve(null, List.of("1.2.3.4"))).isEqualTo("unknown");
    }
}
