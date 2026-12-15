package com.nova.anonymousplanet.gateway.filter;

import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.web.server.SecurityWebFilterChain;

import com.nova.anonymousplanet.gateway.configuration.ReactorMdcInitializer;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 실제 게이트웨이와 가짜 서비스(HTTP 서버)를 띄워, 추적 번호가 표준 헤더로 서비스까지 이어지는지 확인
 */
@SpringBootTest(
        classes = GatewayTracingIntegrationTest.TestApp.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "spring.application.name=test-gateway",
                "spring.cloud.config.enabled=false",
                "spring.cloud.bus.enabled=false",
                "eureka.client.enabled=false",
                "spring.cloud.discovery.enabled=false"
        })
class GatewayTracingIntegrationTest {

    private static final String CLIENT_TRACE = "4bf92f3577b34da6a3ce929d0e0e4736";

    private static final AtomicReference<Headers> RECEIVED = new AtomicReference<>();
    private static final AtomicReference<String> GATEWAY_LOG_TRACE = new AtomicReference<>();
    private static final HttpServer SERVICE = startService();

    @LocalServerPort
    int port;

    private static HttpServer startService() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
            server.createContext("/", exchange -> {
                RECEIVED.set(exchange.getRequestHeaders());
                exchange.sendResponseHeaders(200, -1);
                exchange.close();
            });
            server.start();
            return server;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @AfterAll
    static void stopService() {
        SERVICE.stop(0);
    }

    private Headers call(String... headers) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/test")).GET();
        if (headers.length > 0) {
            request.headers(headers);
        }
        try (HttpClient client = HttpClient.newHttpClient()) {
            assertThat(client.send(request.build(), HttpResponse.BodyHandlers.discarding()).statusCode()).isEqualTo(200);
        }
        return RECEIVED.get();
    }

    /** traceparent 형식: 00-{traceId 32자}-{spanId 16자}-{flags} */
    private static String traceIdOf(Headers headers) {
        assertThat(headers.get("traceparent")).hasSize(1);
        return headers.getFirst("traceparent").split("-")[1];
    }

    @Test
    @DisplayName("추적 번호를 새로 만들어 traceparent로 서비스에 넘기고, 게이트웨이 로그에도 같은 번호가 찍힌다")
    void createsTrace() throws Exception {
        Headers received = call();

        assertThat(traceIdOf(received)).matches("[0-9a-f]{32}");
        assertThat(received.getFirst("X-Trace-Id")).isEqualTo(traceIdOf(received));
        assertThat(GATEWAY_LOG_TRACE.get()).isEqualTo(traceIdOf(received));
    }

    @Test
    @DisplayName("클라이언트가 보낸 X-Trace-Id는 추적 번호로 쓰지 않는다")
    void ignoresClientTraceIdHeader() throws Exception {
        Headers received = call("X-Trace-Id", "my-own-trace");

        assertThat(received.get("X-Trace-Id")).containsExactly(traceIdOf(received));
        assertThat(traceIdOf(received)).isNotEqualTo("my-own-trace");
    }

    @Test
    @DisplayName("표준 traceparent는 이어받고, b3·baggage는 서비스로 넘기지 않는다")
    void onlyW3cIsAccepted() throws Exception {
        Headers received = call(
                "traceparent", "00-" + CLIENT_TRACE + "-00f067aa0ba902b7-00",
                "b3", "80f198ee56343ba864fe8b2a57d3eff7-e457b5a2e4d86bd1-1",
                "baggage", "userId=1");

        assertThat(traceIdOf(received)).isEqualTo(CLIENT_TRACE);
        assertThat(received.containsKey("b3")).isFalse();
        assertThat(received.containsKey("baggage")).isFalse();
    }

    @Configuration(proxyBeanMethods = false)
    @EnableAutoConfiguration
    @Import({InternalHeaderStripFilter.class, TraceIdFilter.class, ReactorMdcInitializer.class})
    static class TestApp {

        @Bean
        RouteLocator testRoutes(RouteLocatorBuilder builder) {
            return builder.routes()
                    .route("test", r -> r.path("/test").uri("http://127.0.0.1:" + SERVICE.getAddress().getPort()))
                    .build();
        }

        @Bean
        GlobalFilter captureLogTraceId() {
            return (exchange, chain) -> chain.filter(exchange)
                    .doOnSuccess(ignored -> GATEWAY_LOG_TRACE.set(MDC.get("traceId")));
        }

        @Bean
        SecurityWebFilterChain permitAll(ServerHttpSecurity http) {
            return http.csrf(ServerHttpSecurity.CsrfSpec::disable)
                    .authorizeExchange(exchange -> exchange.anyExchange().permitAll()).build();
        }
    }
}
