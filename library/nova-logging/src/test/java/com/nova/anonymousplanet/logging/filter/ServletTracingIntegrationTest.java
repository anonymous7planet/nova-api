package com.nova.anonymousplanet.logging.filter;

import com.nova.anonymousplanet.logging.task.MdcTaskDecorator;
import io.micrometer.tracing.Tracer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 실제 서블릿 서버를 띄워, 게이트웨이가 넘긴 traceparent를 이어받는지 확인
 */
@SpringBootTest(classes = ServletTracingIntegrationTest.TestApp.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ServletTracingIntegrationTest {

    private static final String TRACE_ID = "4bf92f3577b34da6a3ce929d0e0e4736";

    @LocalServerPort
    int port;

    private HttpResponse<String> get(String... headers) throws Exception {
        try (HttpClient client = HttpClient.newHttpClient()) {
            return client.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/trace"))
                    .headers(headers).GET().build(), HttpResponse.BodyHandlers.ofString());
        }
    }

    @Test
    @DisplayName("traceparent의 trace id가 로그(MDC)·@Async 같은 다른 스레드·응답 헤더에서 모두 같다")
    void continuesTrace() throws Exception {
        HttpResponse<String> response = get("traceparent", "00-" + TRACE_ID + "-00f067aa0ba902b7-01");

        // 로그의 trace id / 다른 스레드 로그의 trace id / 다른 스레드의 현재 추적
        assertThat(response.body()).isEqualTo(String.join(",", TRACE_ID, TRACE_ID, TRACE_ID));
        assertThat(response.headers().firstValue("X-Trace-Id")).hasValue(TRACE_ID);
        assertThat(response.headers().firstValue("X-Span-Id")).hasValueSatisfying(
                spanId -> assertThat(spanId).matches("[0-9a-f]{16}").isNotEqualTo("00f067aa0ba902b7"));
    }

    @Test
    @DisplayName("traceparent가 없으면 새로 만들고, X-Trace-Id 헤더 값은 쓰지 않는다")
    void createsTrace() throws Exception {
        HttpResponse<String> response = get("X-Trace-Id", "my-own-trace");

        String traceId = response.headers().firstValue("X-Trace-Id").orElseThrow();
        assertThat(traceId).matches("[0-9a-f]{32}");
        assertThat(response.body()).startsWith(traceId);
    }

    @Configuration(proxyBeanMethods = false)
    @EnableAutoConfiguration
    @Import(TraceController.class)
    static class TestApp {
    }

    @RestController
    static class TraceController {
        @Autowired private Tracer tracer;
        @Autowired private MdcTaskDecorator decorator;

        @GetMapping("/trace")
        String trace() {
            CompletableFuture<String> other = new CompletableFuture<>();
            Thread.ofPlatform().start(decorator.decorate(() -> other.complete(
                    MDC.get("traceId") + "," + (tracer.currentSpan() == null ? null : tracer.currentSpan().context().traceId()))));
            return MDC.get("traceId") + "," + other.join();
        }
    }
}
