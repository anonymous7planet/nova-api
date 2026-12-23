package com.nova.anonymousplanet.messaging.producer.outbox;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.nova.anonymousplanet.messaging.configuration.NovaKafkaAutoConfiguration;
import com.nova.anonymousplanet.messaging.configuration.NovaKafkaOutboxAutoConfiguration;
import com.nova.anonymousplanet.messaging.event.NovaEvent;
import com.nova.anonymousplanet.messaging.support.TestEvent;
import com.nova.anonymousplanet.messaging.support.TestTopic;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.DataSourceTransactionManagerAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.JdbcTemplateAutoConfiguration;
import org.springframework.boot.kafka.autoconfigure.KafkaAutoConfiguration;
import org.springframework.boot.test.context.assertj.AssertableApplicationContext;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Outbox(보낼 편지함): 함께 저장·취소, 재시도, 동시 처리, 내용 보호 (Kafka 없이 메모리 DB로 확인)
 * 자동 전송이 끼어들지 않게 확인 간격을 1시간으로 두고, relay()를 직접 부른다.
 */
class NovaKafkaOutboxAutoConfigurationTest {

    private final ApplicationContextRunner withoutTable = new ApplicationContextRunner()
            .withPropertyValues("spring.kafka.listener.auto-startup=false",
                    "nova.kafka.outbox.enabled=true", "nova.kafka.outbox.poll-interval=1h",
                    "spring.datasource.url=" + url())
            .withConfiguration(AutoConfigurations.of(NovaKafkaAutoConfiguration.class, NovaKafkaOutboxAutoConfiguration.class,
                    KafkaAutoConfiguration.class, JacksonAutoConfiguration.class, DataSourceAutoConfiguration.class,
                    DataSourceTransactionManagerAutoConfiguration.class, JdbcTemplateAutoConfiguration.class))
            .withUserConfiguration(FakeSenderConfiguration.class);

    private final ApplicationContextRunner runner = withoutTable.withPropertyValues("spring.datasource.url=" + url()
            + ";INIT=RUNSCRIPT FROM 'classpath:nova/messaging/outbox-event.sql'");

    @Test
    @DisplayName("켜지 않으면 등록되지 않고, 표가 없어도 시작된다")
    void disabledByDefault() {
        withoutTable.withPropertyValues("nova.kafka.outbox.enabled=false").run(context ->
                assertThat(context).hasNotFailed().doesNotHaveBean(OutboxEventPublisher.class).doesNotHaveBean(OutboxRelay.class));
    }

    @Test
    @DisplayName("표가 없으면 시작을 멈추고 실행할 SQL 파일을 알려 준다")
    void failsFastWithoutTable() {
        withoutTable.run(context -> assertThat(context.getStartupFailure()).hasStackTraceContaining("outbox-event.sql"));
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"poll-interval=0s", "batch-size=0", "max-retry-interval=0s"})
    @DisplayName("0 이하 설정은 시작할 때 거부한다")
    void rejectsInvalidProperties(String property) {
        runner.withPropertyValues("nova.kafka.outbox." + property).run(context ->
                assertThat(context.getStartupFailure()).hasStackTraceContaining("nova.kafka.outbox." + property.split("=")[0]));
    }

    @Test
    @DisplayName("업무 저장이 확정되면 이벤트가 남고, 보내면 표에서 지워진다")
    void savedThenSentAndDeleted() {
        runner.run(context -> {
            NovaEvent<TestEvent> event = event();
            save(context, event);
            assertThat(rows(context)).isEqualTo(1);

            assertThat(relay(context).relay()).isEqualTo(1);

            OutboxMessage sent = sender(context).sent.remove();
            assertThat(sent.topic()).isEqualTo(event.topic());
            assertThat(sent.eventId()).isEqualTo(event.eventId());
            assertThat(sent.payload()).contains(event.eventId(), "user@example.com");
            assertThat(rows(context)).isZero();
        });
    }

    @Test
    @DisplayName("업무 저장이 취소되면 이벤트도 함께 취소된다")
    void rolledBackTogether() {
        runner.run(context -> {
            transaction(context).executeWithoutResult(status -> {
                context.getBean(OutboxEventPublisher.class).publish(event());
                status.setRollbackOnly();
            });

            assertThat(rows(context)).isZero();
        });
    }

    @Test
    @DisplayName("트랜잭션 밖에서 부르면 저장하지 않고 오류를 낸다")
    void requiresTransaction() {
        runner.run(context -> {
            assertThatThrownBy(() -> context.getBean(OutboxEventPublisher.class).publish(event()))
                    .isInstanceOf(IllegalStateException.class).hasMessageContaining("@Transactional");
            assertThat(rows(context)).isZero();
        });
    }

    @Test
    @DisplayName("전송에 실패하면 남아 있다가, 다음 시도 시각이 지나면 다시 보낸다")
    void failedEventIsRetried() {
        runner.run(context -> {
            save(context, event());
            sender(context).failing = true;

            assertThat(relay(context).relay()).isZero();
            assertThat(rows(context)).isEqualTo(1);
            assertThat(jdbc(context).queryForObject("SELECT attempts FROM tb_outbox_event", Integer.class)).isEqualTo(1);

            sender(context).failing = false;
            jdbc(context).update("UPDATE tb_outbox_event SET next_attempt_at = ?", LocalDateTime.now().plusMinutes(1));
            assertThat(relay(context).relay()).as("아직 시각이 되지 않음").isZero();

            jdbc(context).update("UPDATE tb_outbox_event SET next_attempt_at = ?", LocalDateTime.now().minusSeconds(1));
            assertThat(relay(context).relay()).isEqualTo(1);
            assertThat(rows(context)).isZero();
        });
    }

    @Test
    @DisplayName("한 번에 batch-size 건까지만 보내고, 나머지는 다음 차례에 저장한 순서대로 보낸다")
    void respectsBatchSize() {
        runner.withPropertyValues("nova.kafka.outbox.batch-size=2").run(context -> {
            List<String> saved = new ArrayList<>();
            for (int i = 0; i < 3; i++) {
                NovaEvent<TestEvent> event = event();
                save(context, event);
                saved.add(event.eventId());
            }

            assertThat(relay(context).relay()).isEqualTo(2);
            assertThat(relay(context).relay()).isEqualTo(1);
            assertThat(sender(context).sent).extracting(OutboxMessage::eventId).containsExactlyElementsOf(saved);
        });
    }

    @Test
    @DisplayName("재시도 간격은 두 배씩 늘고 상한을 넘지 않는다")
    void backoffIsCapped() {
        runner.withPropertyValues("nova.kafka.outbox.max-retry-interval=10s").run(context -> {
            OutboxRelay relay = relay(context);
            assertThat(relay.backoff(0)).isEqualTo(Duration.ofSeconds(1));
            assertThat(relay.backoff(3)).isEqualTo(Duration.ofSeconds(8));
            assertThat(relay.backoff(4)).isEqualTo(Duration.ofSeconds(10));
            assertThat(relay.backoff(Integer.MAX_VALUE)).isEqualTo(Duration.ofSeconds(10));
        });
    }

    @Test
    @DisplayName("여러 서버가 동시에 꺼내도 같은 이벤트를 두 번 꺼내지 않는다")
    void concurrentClaims() {
        runner.run(context -> {
            int events = 40;
            for (int i = 0; i < events; i++) {
                save(context, event());
            }
            JdbcOutboxStore store = context.getBean(JdbcOutboxStore.class);
            ConcurrentLinkedQueue<Long> claimed = new ConcurrentLinkedQueue<>();
            CountDownLatch start = new CountDownLatch(1);
            try (ExecutorService servers = Executors.newFixedThreadPool(4)) {
                List<Future<?>> running = new ArrayList<>();
                for (int i = 0; i < 4; i++) {
                    running.add(servers.submit(() -> {
                        start.await();
                        Optional<OutboxMessage> next;
                        while ((next = store.claimNext(Duration.ofMinutes(1))).isPresent()) {
                            claimed.add(next.get().id());
                        }
                        return null;
                    }));
                }
                start.countDown();
                for (Future<?> server : running) {
                    server.get(20, TimeUnit.SECONDS);
                }
            }
            // 다른 서버가 잠근 행 때문에 먼저 끝난 서버가 있을 수 있으므로 남은 것까지 꺼내 센다
            Optional<OutboxMessage> rest;
            while ((rest = store.claimNext(Duration.ofMinutes(1))).isPresent()) {
                claimed.add(rest.get().id());
            }
            assertThat(claimed).hasSize(events).doesNotHaveDuplicates();
        });
    }

    @Test
    @DisplayName("내용 보호 빈을 등록하면 표에는 가려서 저장하고, 보낼 때 되돌린다")
    void protectsStoredPayload() {
        runner.withUserConfiguration(ProtectorConfiguration.class).run(context -> {
            save(context, event());
            assertThat(jdbc(context).queryForObject("SELECT payload FROM tb_outbox_event", String.class))
                    .doesNotContain("user@example.com");

            relay(context).relay();

            assertThat(sender(context).sent.remove().payload()).contains("user@example.com");
        });
    }

    @Test
    @DisplayName("로그에 쓰는 글자(toString)에 이벤트 내용이 나오지 않는다")
    void toStringHidesPayload() {
        assertThat(new OutboxMessage(1, "event-1", "topic", "user@example.com", null, 0).toString())
                .contains("event-1").doesNotContain("user@example.com");
    }

    private static String url() {
        return "jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
    }

    private static NovaEvent<TestEvent> event() {
        return NovaEvent.of(TestTopic.CREATED, new TestEvent("id", "user@example.com", LocalDateTime.now()));
    }

    private static void save(AssertableApplicationContext context, NovaEvent<?> event) {
        transaction(context).executeWithoutResult(status -> context.getBean(OutboxEventPublisher.class).publish(event));
    }

    private static TransactionTemplate transaction(AssertableApplicationContext context) {
        return new TransactionTemplate(context.getBean(PlatformTransactionManager.class));
    }

    private static OutboxRelay relay(AssertableApplicationContext context) {
        return context.getBean(OutboxRelay.class);
    }

    private static FakeSender sender(AssertableApplicationContext context) {
        return context.getBean(FakeSender.class);
    }

    private static JdbcTemplate jdbc(AssertableApplicationContext context) {
        return context.getBean(JdbcTemplate.class);
    }

    private static int rows(AssertableApplicationContext context) {
        return jdbc(context).queryForObject("SELECT COUNT(*) FROM tb_outbox_event", Integer.class);
    }

    static class FakeSender implements OutboxMessageSender {
        final ConcurrentLinkedQueue<OutboxMessage> sent = new ConcurrentLinkedQueue<>();
        volatile boolean failing;

        @Override
        public void send(OutboxMessage message) {
            if (failing) {
                throw new IllegalStateException("일부러 실패");
            }
            sent.add(message);
        }
    }

    @Configuration(proxyBeanMethods = false)
    static class FakeSenderConfiguration {
        @Bean
        FakeSender fakeSender() {
            return new FakeSender();
        }
    }

    @Configuration(proxyBeanMethods = false)
    static class ProtectorConfiguration {
        @Bean
        OutboxPayloadProtector base64Protector() {
            return new OutboxPayloadProtector() {
                @Override
                public String protect(String payload) {
                    return Base64.getEncoder().encodeToString(payload.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                }

                @Override
                public String restore(String stored) {
                    return new String(Base64.getDecoder().decode(stored), java.nio.charset.StandardCharsets.UTF_8);
                }
            };
        }
    }
}
