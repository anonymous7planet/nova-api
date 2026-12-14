package com.nova.anonymousplanet.logging.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 서비스에서 클라이언트 IP를 구하는 규칙 검증
 */
class ClientUtilsTest {

    @Test
    @DisplayName("게이트웨이가 넣은 X-Client-IP 를 쓰고, X-Forwarded-For 는 읽지 않는다")
    void usesGatewayHeader() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("10.0.0.20");
        request.addHeader("X-Forwarded-For", "6.6.6.6");
        request.addHeader("X-Client-IP", "198.51.100.7");

        assertThat(ClientUtils.getClientIp(request)).isEqualTo("198.51.100.7");
    }

    @Test
    @DisplayName("X-Client-IP 가 없으면 X-Forwarded-For 대신 실제 접속 IP를 쓴다")
    void ignoresForwardedFor() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("10.0.0.20");
        request.addHeader("X-Forwarded-For", "6.6.6.6");

        assertThat(ClientUtils.getClientIp(request)).isEqualTo("10.0.0.20");
    }

    @Test
    @DisplayName("요청이 없으면 unknown")
    void nullRequest() {
        assertThat(ClientUtils.getClientIp(null)).isEqualTo("unknown");
    }
}
