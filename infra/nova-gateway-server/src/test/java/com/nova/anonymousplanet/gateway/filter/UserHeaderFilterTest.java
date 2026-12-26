package com.nova.anonymousplanet.gateway.filter;

import com.nova.anonymousplanet.gateway.configuration.security.model.UserPrincipal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.gateway.filter
 * fileName : UserHeaderFilterTest
 * author : Jinhong Min
 * date : 2026-12-12
 * description :
 * 게이트웨이가 사용자 헤더를 덮어쓰기(set)로 넣어, 같은 헤더에 값이 하나만 가는지 검증
 * (예전에는 추가(add)라서 클라이언트가 먼저 넣은 X-User-Id 가 서비스에서 먼저 읽혔다)
 * 다음 단계(chain)를 요청당 한 번만 실행하는지도 검증한다 (예전에는 로그인 요청이 두 번 처리됐다)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-12      Jinhong Min      최초 생성
 * ==============================================
 */
class UserHeaderFilterTest {

    private final UserHeaderFilter filter = new UserHeaderFilter();

    @Test
    @DisplayName("로그인 요청: 토큰에서 꺼낸 사용자 정보로 헤더를 덮어써 값이 하나만 간다")
    void authenticatedOverwrites() {
        UserPrincipal principal = new UserPrincipal(42L, "uuid-42", "ROLE_USER", "NORMAL", "device-1");
        var auth = new UsernamePasswordAuthenticationToken(principal, null, List.of(new SimpleGrantedAuthority("ROLE_USER")));

        HttpHeaders forwarded = run(MockServerHttpRequest.get("/api/user/v1/me").header("X-User-Id", "1").header("X-Device-Id", "other-device"),
                ReactiveSecurityContextHolder.withAuthentication(auth));

        assertThat(forwarded.get("X-User-Id")).containsExactly("42");
        assertThat(forwarded.get("X-User-Uuid")).containsExactly("uuid-42");
        assertThat(forwarded.get("X-User-Role")).containsExactly("ROLE_USER");
        assertThat(forwarded.get("X-User-Status")).containsExactly("NORMAL");
        assertThat(forwarded.get("X-Device-Id")).as("토큰의 기기 ID").containsExactly("device-1");
        assertThat(calls.get()).as("다음 단계 실행 횟수").isEqualTo(1);
    }

    @Test
    @DisplayName("비로그인 요청: 사용자 헤더를 넣지 않고, IP·경로는 하나만 넣는다")
    void anonymousHasNoUserHeaders() {
        HttpHeaders forwarded = run(MockServerHttpRequest.get("/api/auth/v1/login").header("X-Client-IP", "9.9.9.9"),
                reactor.util.context.Context.empty());

        assertThat(forwarded.containsHeader("X-User-Id")).isFalse();
        assertThat(forwarded.get("X-Client-IP")).hasSize(1);
        assertThat(forwarded.get("X-Request-Path")).containsExactly("/api/auth/v1/login");
        assertThat(calls.get()).as("다음 단계 실행 횟수").isEqualTo(1);
    }

    private final java.util.concurrent.atomic.AtomicInteger calls = new java.util.concurrent.atomic.AtomicInteger();

    private HttpHeaders run(MockServerHttpRequest.BaseBuilder<?> request, reactor.util.context.Context context) {
        AtomicReference<HttpHeaders> forwarded = new AtomicReference<>();
        filter.filter(MockServerWebExchange.from(request), exchange -> {
            calls.incrementAndGet();
            forwarded.set(exchange.getRequest().getHeaders());
            return Mono.empty();
        }).contextWrite(context).block();
        return forwarded.get();
    }
}
