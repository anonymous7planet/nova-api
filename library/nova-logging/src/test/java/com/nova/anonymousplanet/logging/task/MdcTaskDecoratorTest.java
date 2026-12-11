package com.nova.anonymousplanet.logging.task;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.logging.task
 * fileName : MdcTaskDecoratorTest
 * author : Jinhong Min
 * date : 2026-12-11
 * description :
 * MdcTaskDecorator가 작업을 맡긴 스레드의 MDC를 스레드 풀 작업으로 넘기고, 작업 뒤 원래대로 돌리는지 검증
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-11      Jinhong Min      최초 생성
 * ==============================================
 */
class MdcTaskDecoratorTest {

    private final MdcTaskDecorator decorator = new MdcTaskDecorator();

    @AfterEach
    void tearDown() {
        MDC.clear();
    }

    @Test
    @DisplayName("작업을 맡긴 스레드의 MDC가 스레드 풀 작업에서 보인다")
    void copiesCallerMdcToWorkerThread() throws Exception {
        ThreadPoolTaskExecutor executor = singleThreadExecutor();
        try {
            MDC.put("traceId", "trace-123");
            MDC.put("userId", "7");

            CompletableFuture<Map<String, String>> seen = new CompletableFuture<>();
            executor.execute(() -> seen.complete(MDC.getCopyOfContextMap()));

            assertThat(seen.get(5, TimeUnit.SECONDS))
                    .containsEntry("traceId", "trace-123")
                    .containsEntry("userId", "7");
        } finally {
            executor.shutdown();
        }
    }

    @Test
    @DisplayName("작업이 끝나면 작업 스레드의 MDC를 비워 다음 작업에 섞이지 않는다")
    void doesNotLeakToNextTask() throws Exception {
        ThreadPoolTaskExecutor executor = singleThreadExecutor();
        try {
            MDC.put("traceId", "first");
            executor.submit(() -> { }).get(5, TimeUnit.SECONDS);

            MDC.clear(); // 두 번째 요청은 MDC 없이 맡김
            CompletableFuture<Map<String, String>> seen = new CompletableFuture<>();
            executor.execute(() -> seen.complete(MDC.getCopyOfContextMap()));

            Map<String, String> second = seen.get(5, TimeUnit.SECONDS);
            assertThat(second == null || second.isEmpty()).as("두 번째 작업의 MDC는 비어 있어야 한다").isTrue();
        } finally {
            executor.shutdown();
        }
    }

    @Test
    @DisplayName("같은 스레드에서 실행해도 작업 뒤 원래 MDC로 돌아간다")
    void restoresPreviousContext() {
        MDC.put("traceId", "caller");
        Runnable decorated = decorator.decorate(() -> MDC.put("traceId", "changed-inside"));

        decorated.run();

        assertThat(MDC.get("traceId")).isEqualTo("caller");
    }

    private ThreadPoolTaskExecutor singleThreadExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(1);
        executor.setMaxPoolSize(1);
        executor.setTaskDecorator(decorator);
        executor.initialize();
        return executor;
    }
}
