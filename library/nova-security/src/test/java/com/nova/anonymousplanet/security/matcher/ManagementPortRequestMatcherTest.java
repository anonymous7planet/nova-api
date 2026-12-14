package com.nova.anonymousplanet.security.matcher;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 관리 포트가 없을 때의 동작 (실제 포트 확인은 ManagementPortSecurityIntegrationTest)
 */
class ManagementPortRequestMatcherTest {

    @Test
    @DisplayName("관리 포트가 따로 없으면 어떤 요청도 관리 포트 요청으로 보지 않는다")
    void noManagementPort() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setLocalPort(-1);

        assertThat(new ManagementPortRequestMatcher().matches(request)).isFalse();
    }
}
