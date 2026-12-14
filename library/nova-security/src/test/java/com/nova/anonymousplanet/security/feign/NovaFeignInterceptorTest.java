package com.nova.anonymousplanet.security.feign;

import com.nova.anonymousplanet.core.constant.LogContextCode;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.security.context.UserContext;
import com.nova.anonymousplanet.security.context.UserInfo;
import feign.RequestTemplate;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.context.i18n.LocaleContextHolder;

import java.util.Collection;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.security.feign
 * fileName : NovaFeignInterceptorTest
 * author : Jinhong Min
 * date : 2026-12-10
 * description :
 * 서비스 간 호출 시 보안·사용자·추적·언어 정보가 헤더로 전달되는지 검증
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-10      Jinhong Min      최초 생성
 * ==============================================
 */
class NovaFeignInterceptorTest {

    private static final String SECRET = "test-gateway-secret";
    private static final String SERVICE_NAME = "nova-auth-service";

    private final NovaFeignInterceptor interceptor = new NovaFeignInterceptor(SECRET, SERVICE_NAME);

    @AfterEach
    void tearDown() {
        UserContext.clear();
        MDC.clear();
        LocaleContextHolder.resetLocaleContext();
    }

    @Test
    @DisplayName("사용자 정보가 있으면 ID·UUID·권한·상태를 모두 헤더로 넘긴다")
    void propagatesUserInfo() {
        UserContext.setUserInfo(new UserInfo(7L, "uuid-7", UserRoleCode.ADMIN, UserStatusCode.NORMAL, "10.0.0.1"));

        RequestTemplate template = apply();

        assertHeader(template, LogContextCode.GATEWAY_SECRET, SECRET);
        assertHeader(template, LogContextCode.SERVICE_NAME, SERVICE_NAME);
        assertHeader(template, LogContextCode.USER_ID, "7");
        assertHeader(template, LogContextCode.USER_UUID, "uuid-7");
        assertHeader(template, LogContextCode.USER_ROLE, UserRoleCode.ADMIN.getCode());
        assertHeader(template, LogContextCode.USER_STATUS, UserStatusCode.NORMAL.getCode());
    }

    @Test
    @DisplayName("사용자 정보가 없으면(시스템 호출) 보안 헤더만 넘기고 사용자 헤더는 넣지 않는다")
    void withoutUserInfo() {
        RequestTemplate template = apply();

        assertHeader(template, LogContextCode.GATEWAY_SECRET, SECRET);
        assertThat(template.headers()).doesNotContainKeys(
                LogContextCode.USER_ID.getHeaderKey(),
                LogContextCode.USER_UUID.getHeaderKey(),
                LogContextCode.USER_ROLE.getHeaderKey(),
                LogContextCode.USER_STATUS.getHeaderKey());
    }

    @Test
    @DisplayName("MDC의 trace id·클라이언트 IP·기기 ID·기기 종류를 넘겨 받는 쪽 로그가 같은 요청으로 이어진다")
    void propagatesTraceContext() {
        MDC.put(LogContextCode.TRACE_ID.getMdcKey(), "trace-abc");
        MDC.put(LogContextCode.SPAN_ID.getMdcKey(), "span-1");
        MDC.put(LogContextCode.CLIENT_IP.getMdcKey(), "203.0.113.5");
        MDC.put(LogContextCode.DEVICE_ID.getMdcKey(), "device-1");
        MDC.put(LogContextCode.DEVICE_TYPE.getMdcKey(), "IOS");

        RequestTemplate template = apply();

        assertHeader(template, LogContextCode.TRACE_ID, "trace-abc");
        assertHeader(template, LogContextCode.CLIENT_IP, "203.0.113.5");
        assertThat(template.headers().get("X-Forwarded-For")).containsExactly("203.0.113.5");
        assertHeader(template, LogContextCode.DEVICE_ID, "device-1");
        assertHeader(template, LogContextCode.DEVICE_TYPE, "IOS");
        // span id는 서비스마다 새로 만들기 때문에 넘기지 않는다
        assertThat(template.headers()).doesNotContainKey(LogContextCode.SPAN_ID.getHeaderKey());
    }

    @Test
    @DisplayName("MDC 값이 없으면 추적 헤더를 넣지 않는다")
    void noMdcNoTraceHeaders() {
        RequestTemplate template = apply();

        assertThat(template.headers()).doesNotContainKeys(
                LogContextCode.TRACE_ID.getHeaderKey(),
                LogContextCode.CLIENT_IP.getHeaderKey(),
                "X-Forwarded-For");
    }

    @Test
    @DisplayName("현재 요청의 언어를 Accept-Language로 넘긴다")
    void propagatesLocale() {
        LocaleContextHolder.setLocale(Locale.forLanguageTag("en-US"));

        RequestTemplate template = apply();

        assertHeader(template, LogContextCode.ACCEPT_LANGUAGE, "en-US");
    }

    private RequestTemplate apply() {
        RequestTemplate template = new RequestTemplate();
        interceptor.apply(template);
        return template;
    }

    private void assertHeader(RequestTemplate template, LogContextCode code, String expected) {
        Collection<String> values = template.headers().get(code.getHeaderKey());
        assertThat(values).as(code.getHeaderKey()).containsExactly(expected);
    }
}
