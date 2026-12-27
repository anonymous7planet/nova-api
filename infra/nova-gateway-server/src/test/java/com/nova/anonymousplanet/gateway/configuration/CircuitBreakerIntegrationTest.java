package com.nova.anonymousplanet.gateway.configuration;

import com.nova.anonymousplanet.gateway.filter.CustomHeaderFilter;
import com.sun.net.httpserver.HttpServer;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 실제 게이트웨이와 가짜 서비스를 띄워 서킷 브레이커의 차단·복구를 확인 (시험용으로 기준을 작게 줄임)
 */
@SpringBootTest(
        classes = CircuitBreakerIntegrationTest.TestApp.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "spring.application.name=test-gateway",
                "spring.cloud.config.enabled=false",
                "spring.cloud.bus.enabled=false",
                "eureka.client.enabled=false",
                "nova.security.x-gateway-secret=test-secret",
                "nova.security.client-header-value=test-app",
                "resilience4j.circuitbreaker.configs.default.sliding-window-size=4",
                "resilience4j.circuitbreaker.configs.default.minimum-number-of-calls=4",
                "resilience4j.circuitbreaker.configs.default.wait-duration-in-open-state=1s",
                "resilience4j.circuitbreaker.configs.default.permitted-number-of-calls-in-half-open-state=2",
                "resilience4j.timelimiter.configs.default.timeout-duration=500ms",
                "resilience4j.timelimiter.instances.system-service.timeout-duration=5s",
                // 꺼진 포트의 "연결 거절"은 PC 가 바쁘면 500ms 보다 늦게 온다. 시간 초과로 먼저 끝나지 않도록 넉넉히 둔다
                "resilience4j.timelimiter.instances.notification-service.timeout-duration=30s"
        })
class CircuitBreakerIntegrationTest {

    private enum Mode { OK, SLOW, ERROR }

    private static volatile Mode mode = Mode.OK;
    private static final AtomicInteger RECEIVED = new AtomicInteger();
    private static final HttpServer SERVICE = startService();

    @LocalServerPort
    int port;

    @Autowired
    CircuitBreakerRegistry registry;

    private static HttpServer startService() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
            server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
            server.createContext("/", exchange -> {
                RECEIVED.incrementAndGet();
                if (mode == Mode.SLOW) {
                    try {
                        Thread.sleep(1000);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                }
                byte[] body = "from-service".getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(mode == Mode.ERROR ? 500 : 200, body.length);
                exchange.getResponseBody().write(body);
                exchange.close();
            });
            server.start();
            return server;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Eureka 대신 고정 주소로 서비스를 찾게 한다. 알림 서비스는 꺼진 포트로 둔다 */
    @DynamicPropertySource
    static void services(DynamicPropertyRegistry properties) {
        String uri = "http://127.0.0.1:" + SERVICE.getAddress().getPort();
        for (String service : new String[]{"NOVA-AUTH-SERVICE", "NOVA-SYSTEM-SERVICE", "NOVA-MEMBER-SERVICE"}) {
            properties.add("spring.cloud.discovery.client.simple.instances.[" + service + "][0].uri", () -> uri);
        }
        properties.add("spring.cloud.discovery.client.simple.instances.[NOVA-NOTIFICATION-SERVICE][0].uri", () -> "http://127.0.0.1:1");
    }

    @AfterAll
    static void stopService() {
        SERVICE.stop(0);
    }

    @BeforeEach
    void reset() {
        registry.getAllCircuitBreakers().forEach(CircuitBreaker::reset);
        mode = Mode.OK;
        RECEIVED.set(0);
    }

    private HttpResponse<String> call(String path, String appHeader) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("X-Nova-Secret", appHeader).GET().build();
        try (HttpClient client = HttpClient.newHttpClient()) {
            return client.send(request, HttpResponse.BodyHandlers.ofString());
        }
    }

    private HttpResponse<String> call(String path) throws Exception {
        return call(path, "test-app");
    }

    @Test
    @DisplayName("응답이 늦으면 504, 계속되면 서비스로 보내지 않고 바로 503 안내. 다른 서비스는 계속 쓸 수 있다")
    void opensWhenSlow() throws Exception {
        mode = Mode.SLOW;
        for (int i = 0; i < 4; i++) {
            assertThat(call("/api/auth/v1/test").statusCode()).isEqualTo(504);
        }
        int received = RECEIVED.get();

        HttpResponse<String> blocked = call("/api/auth/v1/test");

        assertThat(blocked.statusCode()).isEqualTo(503);
        assertThat(blocked.body()).contains("GATEWAY-503-02");
        assertThat(RECEIVED).hasValue(received);
        mode = Mode.OK;
        assertThat(call("/api/system/v1/test").statusCode()).isEqualTo(200);
        assertThat(call("/api/member/v1/test").statusCode()).as("회원 서비스는 auth 와 따로 센다").isEqualTo(200);
    }

    @Test
    @DisplayName("서비스가 꺼져 있어도 차단한다")
    void opensWhenDown() throws Exception {
        for (int i = 0; i < 4; i++) {
            assertThat(call("/api/notification/v1/test").body()).contains("GATEWAY-503-01");
        }

        assertThat(call("/api/notification/v1/test").body()).contains("GATEWAY-503-02");
    }

    @Test
    @DisplayName("기다린 뒤 서비스가 살아나 있으면 자동으로 다시 연결한다")
    void recovers() throws Exception {
        mode = Mode.SLOW;
        for (int i = 0; i < 4; i++) {
            call("/api/auth/v1/test");
        }
        assertThat(call("/api/auth/v1/test").statusCode()).isEqualTo(503);
        mode = Mode.OK;
        Thread.sleep(1200);

        assertThat(call("/api/auth/v1/test").statusCode()).isEqualTo(200);
        assertThat(call("/api/auth/v1/test").statusCode()).isEqualTo(200);

        assertThat(registry.circuitBreaker("auth-service").getState()).isEqualTo(CircuitBreaker.State.CLOSED);
    }

    @Test
    @DisplayName("서비스가 보낸 500 응답은 그대로 전달하고 실패로 세지 않는다")
    void serviceErrorIsPassedThrough() throws Exception {
        mode = Mode.ERROR;
        for (int i = 0; i < 6; i++) {
            HttpResponse<String> response = call("/api/auth/v1/test");
            assertThat(response.statusCode()).isEqualTo(500);
            assertThat(response.body()).isEqualTo("from-service");
        }
    }

    @Test
    @DisplayName("게이트웨이가 거절한 요청(403)은 세지 않는다")
    void rejectedRequestsAreNotCounted() throws Exception {
        for (int i = 0; i < 4; i++) {
            assertThat(call("/api/auth/v1/test", "wrong").statusCode()).isEqualTo(403);
        }

        assertThat(registry.circuitBreaker("auth-service").getMetrics().getNumberOfBufferedCalls()).isZero();
    }

    @Test
    @DisplayName("instances 설정으로 서비스 하나만 대기 시간을 늘릴 수 있다")
    void timeoutPerService() throws Exception {
        mode = Mode.SLOW;

        assertThat(call("/api/system/v1/test").statusCode()).isEqualTo(200);
    }

    @Configuration(proxyBeanMethods = false)
    @EnableAutoConfiguration
    @Import({GatewayRouteConfiguration.class, GatewayConfiguration.class, CircuitBreakerConfiguration.class, CustomHeaderFilter.class})
    static class TestApp {
        @Bean
        SecurityWebFilterChain permitAll(ServerHttpSecurity http) {
            return http.csrf(ServerHttpSecurity.CsrfSpec::disable)
                    .authorizeExchange(exchange -> exchange.anyExchange().permitAll()).build();
        }
    }
}
