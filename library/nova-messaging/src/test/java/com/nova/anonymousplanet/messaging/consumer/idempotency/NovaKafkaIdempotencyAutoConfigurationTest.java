package com.nova.anonymousplanet.messaging.consumer.idempotency;

import static org.assertj.core.api.Assertions.assertThat;

import com.nova.anonymousplanet.messaging.configuration.NovaKafkaAutoConfiguration;
import com.nova.anonymousplanet.messaging.configuration.NovaKafkaIdempotencyAutoConfiguration;
import com.nova.anonymousplanet.messaging.consumer.EventProcessHandler;
import com.nova.anonymousplanet.messaging.event.NovaEvent;
import com.nova.anonymousplanet.messaging.topic.UserTopic;
import java.time.LocalDateTime;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.DataSourceTransactionManagerAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.JdbcTemplateAutoConfiguration;
import org.springframework.boot.kafka.autoconfigure.KafkaAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaUtils;

/**
 * 중복 처리 방지 자동 설정: DB 유무, 표 준비, 동시 처리, 오래된 기록 삭제 (Kafka 없이 확인)
 */
class NovaKafkaIdempotencyAutoConfigurationTest {

    private final ApplicationContextRunner withoutDb = new ApplicationContextRunner()
            .withPropertyValues("spring.kafka.listener.auto-startup=false")
            .withConfiguration(AutoConfigurations.of(NovaKafkaAutoConfiguration.class,
                    NovaKafkaIdempotencyAutoConfiguration.class, KafkaAutoConfiguration.class,
                    JacksonAutoConfiguration.class));

    private final ApplicationContextRunner withDb = withoutDb
            .withPropertyValues(// 테스트마다 다른 DB를 쓴다 (테스트 메서드마다 이 필드가 새로 만들어진다)
                    "spring.datasource.url=jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=MySQL;DB_CLOSE_DELAY=-1")
            .withConfiguration(AutoConfigurations.of(DataSourceAutoConfiguration.class,
                    DataSourceTransactionManagerAutoConfiguration.class, JdbcTemplateAutoConfiguration.class));

    @Test
    @DisplayName("DB가 없는 서비스는 중복 확인 없이 시작된다")
    void disabledWithoutDataSource() {
        withoutDb.run(context -> assertThat(context).hasNotFailed()
                .hasSingleBean(EventProcessHandler.class).doesNotHaveBean(IdempotentEventExecutor.class));
    }

    @Test
    @DisplayName("enabled=false면 꺼진다")
    void disabledByProperty() {
        withDb.withPropertyValues("nova.kafka.idempotency.enabled=false").run(context ->
                assertThat(context).hasNotFailed().doesNotHaveBean(IdempotentEventExecutor.class));
    }

    @Test
    @DisplayName("표가 없으면 시작을 멈추고 실행할 SQL 파일을 알려 준다")
    void failsFastWithoutTable() {
        withDb.withUserConfiguration(ListenerConfiguration.class).run(context ->
                assertThat(context.getStartupFailure()).hasStackTraceContaining("processed-event.sql"));
    }

    @Test
    @DisplayName("구독하는 코드가 없는 서비스는 표가 없어도 시작된다")
    void tableNotNeededWithoutListener() {
        withDb.run(context -> assertThat(context).hasNotFailed());
    }

    @Test
    @DisplayName("두 곳에서 동시에 처리해도 한 번만 실행된다")
    void concurrentDuplicate() {
        withTable().run(context -> {
            IdempotentEventExecutor executor = context.getBean(IdempotentEventExecutor.class);
            NovaEvent<String> event = NovaEvent.of(UserTopic.REGISTERED, "payload");
            AtomicInteger executed = new AtomicInteger();
            CountDownLatch firstRunning = new CountDownLatch(1);

            try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
                Future<?> first = pool.submit(() -> inGroup(() -> executor.execute(event, () -> {
                    executed.incrementAndGet();
                    firstRunning.countDown();
                    sleep(300); // 아직 저장(커밋) 전인 동안 두 번째가 들어온다
                })));
                assertThat(firstRunning.await(10, TimeUnit.SECONDS)).isTrue();
                Future<?> second = pool.submit(() -> inGroup(() -> executor.execute(event, executed::incrementAndGet)));
                first.get(10, TimeUnit.SECONDS);
                second.get(10, TimeUnit.SECONDS);
            }
            assertThat(executed).hasValue(1);
        });
    }

    @Test
    @DisplayName("보관 기간이 지난 기록만 지운다")
    void deletesOldRecords() {
        withTable().run(context -> {
            ProcessedEventStore store = context.getBean(ProcessedEventStore.class);
            JdbcTemplate jdbc = context.getBean(JdbcTemplate.class);
            store.markProcessed("group", "old", "topic");
            jdbc.update("UPDATE tb_processed_event SET processed_at = ?", LocalDateTime.now().minusDays(8));
            store.markProcessed("group", "new", "topic");

            assertThat(store.deleteProcessedBefore(LocalDateTime.now().minusDays(7))).isEqualTo(1);
            assertThat(jdbc.queryForList("SELECT event_id FROM tb_processed_event", String.class)).containsExactly("new");
        });
    }

    private ApplicationContextRunner withTable() {
        return withDb.withUserConfiguration(ListenerConfiguration.class)
                .withPropertyValues("nova.kafka.idempotency.initialize-schema=true");
    }

    private static void inGroup(Runnable action) {
        KafkaUtils.setConsumerGroupId("group");
        try {
            action.run();
        } finally {
            KafkaUtils.clearConsumerGroupId();
        }
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    @Configuration(proxyBeanMethods = false)
    static class ListenerConfiguration {
        @Bean
        TestListener testListener() {
            return new TestListener();
        }
    }

    static class TestListener {
        @KafkaListener(topics = "test", groupId = "group")
        public void onMessage(String message) {
        }
    }
}
