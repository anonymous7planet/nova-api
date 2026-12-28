package com.nova.anonymousplanet.security.interceptor;

import com.nova.anonymousplanet.core.constant.LogContextCode;
import com.nova.anonymousplanet.core.exception.category.ForbiddenException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.security.interceptor
 * fileName : InternalApiInterceptorTest
 * author : Jinhong Min
 * date : 2026-12-28
 * description : 서비스끼리만 쓰는 API 접근 검사
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-28      Jinhong Min      최초 생성
 * ==============================================
 */
class InternalApiInterceptorTest {

    private final InternalApiInterceptor interceptor = new InternalApiInterceptor();

    @Test
    @DisplayName("다른 서비스가 직접 부르면 통과한다")
    void serviceCall() {
        assertThat(interceptor.preHandle(request("nova-member-service"), new MockHttpServletResponse(), new Object())).isTrue();
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", " ", "nova-gateway-server", "NOVA-GATEWAY-SERVER", " nova-gateway-server "})
    @DisplayName("게이트웨이가 넘긴 요청이거나 부른 서비스를 모르면 403")
    void notServiceCall(String caller) {
        assertThatThrownBy(() -> interceptor.preHandle(request(caller), new MockHttpServletResponse(), new Object()))
                .isInstanceOf(ForbiddenException.class);
    }

    private static MockHttpServletRequest request(String caller) {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/internal/v1/accounts/1/suspend");
        if (caller != null) {
            request.addHeader(LogContextCode.SERVICE_NAME.getHeaderKey(), caller);
        }
        return request;
    }
}
