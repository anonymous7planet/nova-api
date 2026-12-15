package com.nova.anonymousplanet.logging.filter;

import io.micrometer.tracing.Tracer;
import com.nova.anonymousplanet.core.constant.LogContextCode;
import com.nova.anonymousplanet.core.filter.FilterOrder;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.logging.filter
 * fileName : MdcFilterChainTest
 * author : Jinhong Min
 * date : 2026-12-11
 * description :
 * 로그 필터들을 FilterOrder 순서대로 묶었을 때, 다른 필터가 요청 처리 뒤에 남기는 로그에도 MDC가 붙고
 * 요청이 끝나면 MDC가 비워지는지 검증
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-11      Jinhong Min      최초 생성
 * ==============================================
 */
class MdcFilterChainTest {

    private static final String TRACE_KEY = LogContextCode.TRACE_ID.getMdcKey();

    @AfterEach
    void tearDown() {
        MDC.clear();
    }

    @Test
    @DisplayName("MDC 정리 필터가 가장 바깥이다: 정리 < trace < MDC 설정 < 보안 필터")
    void clearFilterIsOutermost() {
        assertThat(FilterOrder.MDC_CLEAR_FILTER).isLessThan(FilterOrder.TRACE_FILTER);
        assertThat(FilterOrder.TRACE_FILTER).isLessThan(FilterOrder.MDC_SETUP_FILTER);
        assertThat(FilterOrder.MDC_SETUP_FILTER).isLessThan(FilterOrder.GATEWAY_SECRET_FILTER);
    }

    @Test
    @DisplayName("보안 필터처럼 안쪽 필터가 요청 처리 뒤에 남기는 로그에도 trace id가 있고, 요청이 끝나면 MDC가 비워진다")
    void mdcAvailableAfterChainInInnerFilters() throws Exception {
        AtomicReference<String> afterChainTrace = new AtomicReference<>();
        Filter securityLikeFilter = (request, response, chain) -> {
            chain.doFilter(request, response);
            afterChainTrace.set(MDC.get(TRACE_KEY)); // 요청 처리 뒤에 남기는 로그 시점
        };

        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/v1/test");

        // FilterOrder 순서: MDC 정리 → trace → MDC 설정 → (보안 등 다른 필터)
        new MockFilterChain(new jakarta.servlet.http.HttpServlet() { },
                new MdcClearFilter(), new TraceAndSpanIdFilter(tracer("trace-abc")), new MdcFilter(), securityLikeFilter)
                .doFilter(request, new MockHttpServletResponse());

        assertThat(afterChainTrace.get()).isEqualTo("trace-abc");
        Map<String, String> left = MDC.getCopyOfContextMap();
        assertThat(left == null || left.isEmpty()).as("요청이 끝나면 MDC는 비어 있어야 한다").isTrue();
    }

    @Test
    @DisplayName("스레드에 이전 요청의 MDC가 남아 있어도 이번 요청 값으로 채운다")
    void staleMdcIsReplaced() throws Exception {
        MDC.put(TRACE_KEY, "stale-trace");
        AtomicReference<String> seen = new AtomicReference<>();

        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/v1/test");

        new MockFilterChain(new jakarta.servlet.http.HttpServlet() { },
                new MdcClearFilter(), new TraceAndSpanIdFilter(tracer("fresh-trace")), new MdcFilter(),
                (req, res, chain) -> seen.set(MDC.get(TRACE_KEY)))
                .doFilter(request, new MockHttpServletResponse());

        assertThat(seen.get()).isEqualTo("fresh-trace");
    }

    /** 현재 추적 번호가 정해져 있는 Tracer */
    private static Tracer tracer(String traceId) {
        Tracer tracer = mock(Tracer.class, RETURNS_DEEP_STUBS);
        when(tracer.currentSpan().context().traceId()).thenReturn(traceId);
        when(tracer.currentSpan().context().spanId()).thenReturn("span-1");
        return tracer;
    }
}
