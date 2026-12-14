package com.nova.anonymousplanet.web.filter;

import com.nova.anonymousplanet.web.configuration.properties.SwaggerProperties;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Swagger 문서(JSON) 요청에 키 헤더를 확인하는지 검증
 */
class SwaggerKeyFilterTest {

    private final SwaggerKeyFilter filter = new SwaggerKeyFilter(
            new SwaggerProperties(true, "X-Nova-Swagger-Key", "test-key", "X-Gateway-Secret", null));

    private MockHttpServletResponse call(String key) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/v3/api-docs");
        if (key != null) {
            request.addHeader("X-Nova-Swagger-Key", key);
        }
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, new MockFilterChain());
        return response;
    }

    @Test
    @DisplayName("키가 맞으면 문서를 준다")
    void correctKey() throws Exception {
        assertThat(call("test-key").getStatus()).isEqualTo(200);
    }

    @Test
    @DisplayName("키가 없거나 틀리면(예전 기본값 nova-default-secret 포함) 403")
    void wrongKey() throws Exception {
        assertThat(call(null).getStatus()).isEqualTo(403);
        assertThat(call("nova-default-secret").getStatus()).isEqualTo(403);
    }
}
