package com.nova.anonymousplanet.gateway.filter;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.gateway.filter
 * fileName : InternalHeaderStripFilterTest
 * author : Jinhong Min
 * date : 2026-12-12
 * description :
 * 클라이언트가 보낸 게이트웨이 전용 헤더(X-User-*, X-Gateway-Secret 등)를 지우고, 나머지는 그대로 두는지 검증
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-12      Jinhong Min      최초 생성
 * ==============================================
 */
class InternalHeaderStripFilterTest {

    private final InternalHeaderStripFilter filter = new InternalHeaderStripFilter();

    @Test
    @DisplayName("사용자 정보·게이트웨이 시크릿·IP 등 게이트웨이 전용 헤더를 모두 지운다 (대소문자 무관)")
    void stripsInternalHeaders() {
        HttpHeaders forwarded = run(MockServerHttpRequest.get("/api/user/v1/me")
                .header("X-User-Id", "1")
                .header("x-user-uuid", "00000000-0000-0000-0000-000000000001")
                .header("X-User-Role", "ROLE_ADMIN")
                .header("X-User-Status", "NORMAL")
                .header("X-Gateway-Secret", "guess")
                .header("X-Client-IP", "1.2.3.4")
                .header("X-Request-Path", "/fake")
                .header("X-Span-Id", "fake-span")
                .header("X-Service-Name", "fake"));

        assertThat(InternalHeaderStripFilter.INTERNAL_HEADERS).allSatisfy(name ->
                assertThat(forwarded.containsHeader(name)).as(name).isFalse());
    }

    @Test
    @DisplayName("프론트가 보내는 일반 헤더(인증, 언어, 앱 키, trace id, 기기 정보)는 그대로 둔다")
    void keepsClientHeaders() {
        HttpHeaders forwarded = run(MockServerHttpRequest.get("/api/user/v1/me")
                .header("Authorization", "Bearer token")
                .header("Accept-Language", "en")
                .header("X-Nova-Secret", "app-key")
                .header("X-Trace-Id", "trace-1")
                .header("X-Device-Type", "IOS")
                .header("X-User-Id", "1"));

        assertThat(forwarded.getFirst("Authorization")).isEqualTo("Bearer token");
        assertThat(forwarded.getFirst("Accept-Language")).isEqualTo("en");
        assertThat(forwarded.getFirst("X-Nova-Secret")).isEqualTo("app-key");
        assertThat(forwarded.getFirst("X-Trace-Id")).isEqualTo("trace-1");
        assertThat(forwarded.getFirst("X-Device-Type")).isEqualTo("IOS");
        assertThat(forwarded.containsHeader("X-User-Id")).isFalse();
    }

    @Test
    @DisplayName("다른 모든 필터보다 먼저 실행된다 (TraceIdFilter 보다 앞)")
    void runsFirst() {
        assertThat(filter.getOrder()).isLessThan(new TraceIdFilter("nova-gateway-server").getOrder());
    }

    private HttpHeaders run(MockServerHttpRequest.BaseBuilder<?> request) {
        AtomicReference<HttpHeaders> forwarded = new AtomicReference<>();
        filter.filter(MockServerWebExchange.from(request), exchange -> {
            forwarded.set(exchange.getRequest().getHeaders());
            return Mono.empty();
        }).block();
        return forwarded.get();
    }
}
