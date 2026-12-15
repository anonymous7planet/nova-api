package com.nova.anonymousplanet.gateway.filter;

import com.nova.anonymousplanet.gateway.configuration.GatewayConfiguration;
import com.nova.anonymousplanet.gateway.configuration.GatewayRouteConfiguration;
import com.nova.anonymousplanet.gateway.configuration.RateLimitConfiguration;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.cloud.gateway.filter.ratelimit.RedisRateLimiter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 요청 수 제한 통합 테스트: 게이트웨이를 진짜 Redis 와 함께 띄우고 HTTP 로 호출한다 (로그인 제한을 6초에 3번으로 줄여서 확인).
 * - Docker 가 꺼져 있으면 건너뛴다. CI 에서는 auth 서비스의 DockerInCiTest 가 Docker 유무를 확인한다.
 * - 이미지 버전은 docker/local/docker-compose.yml 과 맞춘다.
 */
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(
        classes = RateLimitIntegrationTest.TestApp.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "spring.application.name=test-gateway",
                "spring.cloud.config.enabled=false",
                "spring.cloud.bus.enabled=false",
                "eureka.client.enabled=false",
                "nova.security.x-gateway-secret=test-secret",
                "nova.gateway.rate-limit.auth.requests=3",
                "nova.gateway.rate-limit.auth.seconds=6"
        })
class RateLimitIntegrationTest {

    @Container
    @ServiceConnection(name = "redis")
    static final GenericContainer<?> REDIS = new GenericContainer<>("redis:7-alpine").withExposedPorts(6379);

    private static final AtomicInteger RECEIVED = new AtomicInteger();
    private static final HttpServer SERVICE = startService();

    @LocalServerPort
    int port;

    @Autowired
    ReactiveStringRedisTemplate redis;

    @Autowired
    RedisRateLimiter limiter;

    private static HttpServer startService() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
            server.createContext("/", exchange -> {
                RECEIVED.incrementAndGet();
                exchange.sendResponseHeaders(200, -1);
                exchange.close();
            });
            server.start();
            return server;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @DynamicPropertySource
    static void services(DynamicPropertyRegistry properties) {
        properties.add("spring.cloud.discovery.client.simple.instances.[NOVA-AUTH-SERVICE][0].uri",
                () -> "http://127.0.0.1:" + SERVICE.getAddress().getPort());
    }

    @AfterAll
    static void stopService() {
        SERVICE.stop(0);
    }

    @BeforeEach
    void reset() {
        redis.execute(connection -> connection.serverCommands().flushDb()).blockLast();
        RECEIVED.set(0);
    }

    private HttpResponse<String> post(String path) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                .POST(HttpRequest.BodyPublishers.noBody()).build();
        try (HttpClient client = HttpClient.newHttpClient()) {
            return client.send(request, HttpResponse.BodyHandlers.ofString());
        }
    }

    @Test
    @DisplayName("로그인·가입을 합쳐 3번까지 통과하고 4번째는 서비스로 보내지 않고 429. 다른 API는 계속 쓸 수 있다")
    void limitsAuthPaths() throws Exception {
        assertThat(post("/api/auth/v1/login").statusCode()).isEqualTo(200);
        assertThat(post("/api/auth/v1/login").statusCode()).isEqualTo(200);
        assertThat(post("/api/auth/v1/signup").statusCode()).isEqualTo(200);

        HttpResponse<String> blocked = post("/api/auth/v1/login");

        assertThat(blocked.statusCode()).isEqualTo(429);
        assertThat(blocked.headers().firstValue("Retry-After")).hasValue("2");
        assertThat(blocked.body()).contains("COMMON-429-00");
        assertThat(RECEIVED).hasValue(3);
        assertThat(post("/api/auth/v1/token/refresh").statusCode()).isEqualTo(200);
    }

    @Test
    @DisplayName("Retry-After 만큼 기다리면 다시 한 번 통과한다")
    void refills() throws Exception {
        HttpResponse<String> response = post("/api/auth/v1/login");
        for (int i = 0; i < 10 && response.statusCode() != 429; i++) {
            response = post("/api/auth/v1/login");
        }
        assertThat(response.statusCode()).isEqualTo(429);

        Thread.sleep(Long.parseLong(response.headers().firstValue("Retry-After").orElseThrow()) * 1000);

        assertThat(post("/api/auth/v1/login").statusCode()).isEqualTo(200);
    }

    @Test
    @DisplayName("한 사용자가 다 써도 다른 사용자는 영향을 받지 않는다")
    void countsPerKey() {
        boolean blocked = false;
        for (int i = 0; i < 10 && !blocked; i++) {
            blocked = !limiter.isAllowed(RateLimitConfiguration.AUTH, "user:a").block().isAllowed();
        }

        assertThat(blocked).isTrue();
        assertThat(limiter.isAllowed(RateLimitConfiguration.AUTH, "user:b").block().isAllowed()).isTrue();
    }

    @Test
    @DisplayName("Redis 가 멈추면 막지 않고 통과시킨다")
    void passesWhenRedisStops() throws Exception {
        REDIS.getDockerClient().pauseContainerCmd(REDIS.getContainerId()).exec();
        try {
            for (int i = 0; i < 4; i++) {
                assertThat(post("/api/auth/v1/login").statusCode()).isEqualTo(200);
            }
        } finally {
            REDIS.getDockerClient().unpauseContainerCmd(REDIS.getContainerId()).exec();
        }
    }

    @Configuration(proxyBeanMethods = false)
    @EnableAutoConfiguration
    @Import({GatewayRouteConfiguration.class, GatewayConfiguration.class, RateLimitConfiguration.class,
            RateLimitFilter.class, ClientIpResolveFilter.class})
    static class TestApp {
        @Bean
        SecurityWebFilterChain permitAll(ServerHttpSecurity http) {
            return http.csrf(ServerHttpSecurity.CsrfSpec::disable)
                    .authorizeExchange(exchange -> exchange.anyExchange().permitAll()).build();
        }
    }
}
