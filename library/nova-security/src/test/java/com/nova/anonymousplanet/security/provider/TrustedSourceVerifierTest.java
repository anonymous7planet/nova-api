package com.nova.anonymousplanet.security.provider;

import com.nova.anonymousplanet.core.constant.LogContextCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockHttpServletRequest;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.security.provider
 * fileName : TrustedSourceVerifierTest
 * author : Jinhong Min
 * date : 2026-12-14
 * description :
 * 요청 출처 확인: 게이트웨이 IP · Eureka 등록 서비스 · 설정 허용 IP(단일 IP·CIDR·IPv6) 중 하나면 허용
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-14      Jinhong Min      최초 생성
 * ==============================================
 */
class TrustedSourceVerifierTest {

    private final GatewayIpProvider gatewayIpProvider = mock(GatewayIpProvider.class);
    private final DiscoveryIpProvider discoveryIpProvider = mock(DiscoveryIpProvider.class);

    private TrustedSourceVerifier verifier(String... allowedIps) {
        return new TrustedSourceVerifier(gatewayIpProvider, discoveryIpProvider, List.of(allowedIps));
    }

    private MockHttpServletRequest requestFrom(String remoteAddr) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/v1/login");
        request.setRemoteAddr(remoteAddr);
        return request;
    }

    @Test
    @DisplayName("Eureka 에 등록된 게이트웨이 IP 면 허용")
    void gatewayIp() {
        when(gatewayIpProvider.isGatewayIp("10.1.0.5")).thenReturn(true);
        assertThat(verifier().isTrusted(requestFrom("10.1.0.5"))).isTrue();
    }

    @Test
    @DisplayName("Eureka 에 등록된 서비스 IP + 서비스 이름 헤더면 허용 (서비스 간 호출)")
    void registeredService() {
        MockHttpServletRequest request = requestFrom("10.1.0.7");
        request.addHeader(LogContextCode.SERVICE_NAME.getHeaderKey(), "nova-user-service");
        when(discoveryIpProvider.isTrustedService("10.1.0.7", "nova-user-service")).thenReturn(true);

        assertThat(verifier().isTrusted(request)).isTrue();
    }

    @Test
    @DisplayName("허용 IP 설정이 없으면(운영 기본값) 게이트웨이·서비스가 아닌 IP는 모두 거부")
    void deniedWithoutAllowedIps() {
        assertThat(verifier().isTrusted(requestFrom("127.0.0.1"))).isFalse();
    }

    @ParameterizedTest(name = "{0} 허용")
    @ValueSource(strings = {"127.0.0.1", "0:0:0:0:0:0:0:1", "::1", "192.168.10.1", "192.168.10.254"})
    @DisplayName("단일 IP·IPv6 루프백·CIDR 대역에 들어가면 허용")
    void allowedIps(String remoteAddr) {
        TrustedSourceVerifier verifier = verifier("127.0.0.1", "::1", "192.168.10.0/24");
        assertThat(verifier.isTrusted(requestFrom(remoteAddr))).isTrue();
    }

    @ParameterizedTest(name = "{0} 거부")
    @ValueSource(strings = {"127.0.0.2", "192.168.11.1", "10.0.0.1", " "})
    @DisplayName("허용 목록 밖의 IP·빈 값은 거부")
    void notAllowedIps(String remoteAddr) {
        TrustedSourceVerifier verifier = verifier("127.0.0.1", "::1", "192.168.10.0/24");
        assertThat(verifier.isTrusted(requestFrom(remoteAddr))).isFalse();
    }

    @Test
    @DisplayName("빈 항목은 무시하고, 잘못된 IP·CIDR 표기는 시작 단계에서 실패")
    void invalidEntries() {
        assertThat(verifier(" ", "").isAllowedIp("127.0.0.1")).isFalse();
        assertThatThrownBy(() -> verifier("10.0.0.0/99")).isInstanceOf(IllegalArgumentException.class);
    }
}
