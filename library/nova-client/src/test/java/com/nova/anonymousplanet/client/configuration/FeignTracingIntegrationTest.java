package com.nova.anonymousplanet.client.configuration;

import com.sun.net.httpserver.HttpServer;
import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationRegistry;
import io.micrometer.tracing.Tracer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.bind.annotation.GetMapping;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Feign 호출에 현재 요청의 trace id가 표준 헤더 traceparent로 붙는지 확인
 */
class FeignTracingIntegrationTest {

    @Test
    @DisplayName("Feign 호출은 현재 trace id를 traceparent로 넘긴다")
    void propagatesTraceparent() throws Exception {
        AtomicReference<String> traceparent = new AtomicReference<>();
        AtomicReference<String> currentTrace = new AtomicReference<>();
        HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/ping", exchange -> {
            traceparent.set(exchange.getRequestHeaders().getFirst("traceparent"));
            exchange.sendResponseHeaders(200, -1);
            exchange.close();
        });
        server.start();

        try (ConfigurableApplicationContext context = new SpringApplicationBuilder(TestApp.class)
                .web(WebApplicationType.NONE)
                .run("--test.server.url=http://127.0.0.1:" + server.getAddress().getPort())) {
            Tracer tracer = context.getBean(Tracer.class);
            PingClient client = context.getBean(PingClient.class);

            Observation.createNotStarted("test.request", context.getBean(ObservationRegistry.class)).observe(() -> {
                currentTrace.set(tracer.currentSpan().context().traceId());
                client.ping();
            });
        } finally {
            server.stop(0);
        }

        assertThat(currentTrace.get()).matches("[0-9a-f]{32}");
        assertThat(traceparent.get()).startsWith("00-" + currentTrace.get() + "-");
    }

    @FeignClient(name = "ping-client", url = "${test.server.url}")
    interface PingClient {
        @GetMapping("/ping")
        void ping();
    }

    @Configuration(proxyBeanMethods = false)
    @EnableAutoConfiguration
    @EnableFeignClients(clients = PingClient.class)
    static class TestApp {
    }
}
