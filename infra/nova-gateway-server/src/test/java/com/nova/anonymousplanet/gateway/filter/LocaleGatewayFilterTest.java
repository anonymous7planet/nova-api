package com.nova.anonymousplanet.gateway.filter;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.gateway.filter
 * fileName : LocaleGatewayFilterTest
 * author : Jinhong Min
 * date : 2026-12-11
 * description :
 * 게이트웨이가 클라이언트의 Accept-Language 를 지원 언어(ko·en·ja·zh) 하나로 맞춰 하위 서비스에 넘기는지 검증
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-11      Jinhong Min      최초 생성
 * ==============================================
 */
class LocaleGatewayFilterTest {

    private final LocaleGatewayFilter filter = new LocaleGatewayFilter();

    @Test
    @DisplayName("Accept-Language 를 지원 언어 하나로 맞춰 넘긴다 (en-US,en;q=0.9 → en, zh-Hans-CN → zh)")
    void normalizesToSupportedLanguage() {
        assertThat(forwardedLanguage(MockServerHttpRequest.get("/").header("Accept-Language", "en-US,en;q=0.9"))).isEqualTo("en");
        assertThat(forwardedLanguage(MockServerHttpRequest.get("/").header("Accept-Language", "zh-Hans-CN"))).isEqualTo("zh");
        assertThat(forwardedLanguage(MockServerHttpRequest.get("/").header("Accept-Language", "fr-FR,ja;q=0.8"))).isEqualTo("ja");
    }

    @Test
    @DisplayName("언어 헤더가 없거나 지원하지 않는 언어면 서버 OS 언어가 아니라 한국어(ko)를 넘긴다")
    void defaultsToKorean() {
        assertThat(forwardedLanguage(MockServerHttpRequest.get("/api/test"))).isEqualTo("ko");
        assertThat(forwardedLanguage(MockServerHttpRequest.get("/api/test").header("Accept-Language", "fr"))).isEqualTo("ko");
    }

    @Test
    @DisplayName("예전 헤더(X-Locale·X-Lang)는 읽지 않는다")
    void ignoresOldHeaders() {
        assertThat(forwardedLanguage(MockServerHttpRequest.get("/").header("X-Locale", "en").header("X-Lang", "ja"))).isEqualTo("ko");
    }

    private String forwardedLanguage(MockServerHttpRequest.BaseBuilder<?> request) {
        AtomicReference<ServerHttpRequest> forwarded = new AtomicReference<>();
        filter.filter(MockServerWebExchange.from(request), exchange -> {
            forwarded.set(exchange.getRequest());
            return Mono.empty();
        }).block();
        return forwarded.get().getHeaders().getFirst("Accept-Language");
    }
}
