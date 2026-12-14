package com.nova.anonymousplanet.client.configuration;

import com.sun.net.httpserver.HttpServer;
import feign.RetryableException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.http.converter.autoconfigure.HttpMessageConvertersAutoConfiguration;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.cloud.openfeign.FeignAutoConfiguration;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.time.Duration;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.client.configuration
 * fileName : NovaFeignAutoConfigurationIntegrationTest
 * author : Jinhong Min
 * date : 2026-12-10
 * description :
 * 실제 @FeignClient에 공통 설정(타임아웃·재시도)이 적용되는지 검증
 * - 응답을 늦게 주는 테스트용 HTTP 서버를 띄우고, 응답 타임아웃이 났을 때 요청이 몇 번 들어오는지 센다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-10      Jinhong Min      최초 생성
 * 2026-12-14      Jinhong Min      서버가 요청을 늦게 세는 경우(빌드 부하)에도 흔들리지 않도록 호출 수를 기다렸다 확인
 * ==============================================
 */
class NovaFeignAutoConfigurationIntegrationTest {

    private HttpServer server;
    private final AtomicInteger hits = new AtomicInteger();

    @BeforeEach
    void startSlowServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.setExecutor(Executors.newCachedThreadPool());
        server.createContext("/slow", exchange -> {
            hits.incrementAndGet();
            try {
                Thread.sleep(1_000); // 응답 타임아웃(200ms)보다 늦게 응답
                exchange.sendResponseHeaders(200, -1);
            } catch (Exception ignored) {
                // 클라이언트가 먼저 연결을 끊을 수 있다
            } finally {
                exchange.close();
            }
        });
        server.start();
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    private ApplicationContextRunner runner() {
        return new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(
                        JacksonAutoConfiguration.class,
                        HttpMessageConvertersAutoConfiguration.class,
                        FeignAutoConfiguration.class,
                        NovaFeignAutoConfiguration.class))
                .withUserConfiguration(TestFeignConfig.class)
                .withPropertyValues(
                        "test.server.url=http://127.0.0.1:" + server.getAddress().getPort(),
                        "nova.client.read-timeout=200ms",
                        "nova.client.retry.max-attempts=3",
                        "nova.client.retry.period=10ms",
                        "nova.client.retry.max-period=10ms");
    }

    /**
     * 클라이언트는 응답 타임아웃만 보고 다음 시도로 넘어가므로, 부하가 크면 서버가 요청을 늦게 셀 수 있다.
     * 기대한 수에 닿을 때까지(최대 3초) 기다린 뒤, 더 들어오는 요청이 없는지 잠시 더 보고 최종 호출 수를 돌려준다.
     */
    private int awaitHits(int expected) throws InterruptedException {
        long deadline = System.nanoTime() + Duration.ofSeconds(3).toNanos();
        while (hits.get() < expected && System.nanoTime() < deadline) {
            Thread.sleep(20);
        }
        Thread.sleep(300);
        return hits.get();
    }

    @Test
    @DisplayName("조회(GET) 요청은 응답 타임아웃 후 총 3번까지 시도한다")
    void getIsRetried() {
        runner().run(context -> {
            SlowClient client = context.getBean(SlowClient.class);

            assertThatThrownBy(client::get).isInstanceOf(RetryableException.class);
            assertThat(awaitHits(3)).isEqualTo(3);
        });
    }

    @Test
    @DisplayName("저장(POST) 요청은 응답 타임아웃이 나도 재시도하지 않는다 (1번만 호출)")
    void postIsNotRetried() {
        runner().run(context -> {
            SlowClient client = context.getBean(SlowClient.class);

            assertThatThrownBy(client::post).isInstanceOf(RetryableException.class);
            assertThat(awaitHits(1)).isEqualTo(1);
        });
    }

    @FeignClient(name = "slow-client", url = "${test.server.url}")
    interface SlowClient {

        @GetMapping("/slow")
        String get();

        @PostMapping("/slow")
        String post();
    }

    @Configuration(proxyBeanMethods = false)
    @EnableFeignClients(clients = SlowClient.class)
    static class TestFeignConfig {
    }
}
