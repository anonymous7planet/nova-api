package com.nova.anonymousplanet.logging.filter;

import com.nova.anonymousplanet.core.constant.LogContextCode;
import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.logging.filter
 * fileName : TraceAndSpanIdFilter
 * author : Jinhong Min
 * date : 2025-12-04
 * description : 현재 요청의 traceId와 spanId를 응답 헤더(X-Trace-Id, X-Span-Id)와 로그 필터에 넘긴다
 * traceId는 요청 전체(gateway~모든 서비스)에 대한 고유값
 * spanId는 각 서비스(구간) 요청 하나에 대한 고유값
 * 번호는 직접 만들지 않는다. Micrometer Tracing이 표준 헤더 traceparent를 이어받거나 새로 만든다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2025-12-04      Jinhong Min      최초 생성
 * 2026-12-15      Jinhong Min      번호 생성 제거, Micrometer Tracing의 현재 추적 번호 사용
 * ==============================================
 */
public class TraceAndSpanIdFilter extends OncePerRequestFilter {

    private final Tracer tracer;

    public TraceAndSpanIdFilter(Tracer tracer) {
        this.tracer = tracer;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain)
            throws ServletException, IOException {

        Span span = tracer.currentSpan();
        // 추적을 끈 앱이면 번호가 없거나 비어 있다
        if (span != null && !span.context().traceId().isBlank()) {
            apply(request, response, LogContextCode.TRACE_ID, span.context().traceId());
            apply(request, response, LogContextCode.SPAN_ID, span.context().spanId());
        }

        filterChain.doFilter(request, response);
    }

    /** 다음 필터(MdcFilter)가 쓰도록 request에, 클라이언트가 확인하도록 응답 헤더에 넣는다 */
    private static void apply(HttpServletRequest request, HttpServletResponse response, LogContextCode code, String value) {
        request.setAttribute(code.getMdcKey(), value);
        response.setHeader(code.getHeaderKey(), value);
    }
}
