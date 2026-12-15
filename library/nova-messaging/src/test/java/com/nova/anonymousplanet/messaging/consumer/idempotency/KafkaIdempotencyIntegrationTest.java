package com.nova.anonymousplanet.messaging.consumer.idempotency;

import static org.assertj.core.api.Assertions.assertThat;

import com.nova.anonymousplanet.messaging.configuration.NovaKafkaAutoConfiguration;
import com.nova.anonymousplanet.messaging.configuration.NovaKafkaIdempotencyAutoConfiguration;
import com.nova.anonymousplanet.messaging.consumer.AbstractEventConsumer;
import com.nova.anonymousplanet.messaging.consumer.EventProcessHandler;
import com.nova.anonymousplanet.messaging.event.NovaEvent;
import com.nova.anonymousplanet.messaging.producer.NovaEventPublisher;
import com.nova.anonymousplanet.messaging.schema.user.UserEvent;
import com.nova.anonymousplanet.messaging.topic.UserTopic;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.DataSourceTransactionManagerAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.JdbcTemplateAutoConfiguration;
import org.springframework.boot.kafka.autoconfigure.KafkaAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.test.context.EmbeddedKafka;

/**
 * 테스트용 Kafka와 메모리 DB(H2)로 같은 메시지가 두 번 와도 한 번만 처리하는지 확인한다.
 * 메시지는 파티션 1개로 순서대로 처리되므로, 마지막에 보낸 메시지가 처리됐으면 앞의 것도 끝난 것이다.
 */
@SpringBootTest(classes = KafkaIdempotencyIntegrationTest.TestApp.class, properties = {
        "spring.kafka.bootstrap-servers=${spring.embedded.kafka.brokers}",
        "spring.kafka.consumer.auto-offset-reset=earliest",
        "spring.datasource.url=jdbc:h2:mem:idempotency;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "nova.kafka.retry.initial-interval=50ms",
        "nova.kafka.idempotency.initialize-schema=true"
})
@EmbeddedKafka(partitions = 1, topics = KafkaIdempotencyIntegrationTest.TOPIC)
class KafkaIdempotencyIntegrationTest {

    static final String TOPIC = "nova.user.registration.v1";

    @Autowired private NovaEventPublisher publisher;
    @Autowired private HandlerListener handlerListener;
    @Autowired private AbstractListener abstractListener;
    @Autowired private JdbcTemplate jdbc;

    @BeforeEach
    void reset() {
        handlerListener.failCount = 0;
        handlerListener.processed.clear();
        abstractListener.processed.clear();
        jdbc.update("DELETE FROM tb_processed_event");
        jdbc.update("DELETE FROM tb_work");
    }

    @Test
    @DisplayName("같은 메시지가 두 번 와도 구독 그룹마다 한 번만 처리한다")
    void duplicateIsSkippedPerGroup() throws Exception {
        NovaEvent<UserEvent.Registered> event = event();
        NovaEvent<UserEvent.Registered> last = event();

        publisher.publish(TOPIC, event);
        publisher.publish(TOPIC, event);
        publisher.publish(TOPIC, last);

        // 다른 테스트가 남긴 메시지가 섞일 수 있으므로 마지막 메시지까지 모은 뒤 이 이벤트의 횟수만 센다
        assertThat(processedUntil(handlerListener.processed, last)).containsOnlyOnce(event.eventId());
        assertThat(processedUntil(abstractListener.processed, last)).containsOnlyOnce(event.eventId());
    }

    @Test
    @DisplayName("처리에 실패하면 기록과 업무 데이터가 함께 취소되고, 재시도로 다시 처리한다")
    void failureRollsBackAndRetries() throws Exception {
        handlerListener.failCount = 2;
        NovaEvent<UserEvent.Registered> event = event();
        NovaEvent<UserEvent.Registered> last = event();

        publisher.publish(TOPIC, event);
        publisher.publish(TOPIC, last);

        assertThat(handlerListener.next()).isEqualTo(event.eventId());
        assertThat(handlerListener.next()).isEqualTo(last.eventId());
        // 실패한 두 번의 INSERT는 취소되고 성공한 한 번만 남는다
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM tb_work WHERE event_id = ?", Integer.class, event.eventId()))
                .isEqualTo(1);
    }

    @Test
    @DisplayName("고유 번호가 없는 이벤트(이전 버전이 보낸 것)는 지금처럼 매번 처리한다")
    void eventWithoutIdIsAlwaysProcessed() throws Exception {
        NovaEvent<UserEvent.Registered> old = new NovaEvent<>(null, TOPIC, event().payload(), LocalDateTime.now());

        publisher.publish(TOPIC, old);
        publisher.publish(TOPIC, old);

        assertThat(handlerListener.next()).isEqualTo("null");
        assertThat(handlerListener.next()).isEqualTo("null");
    }

    private static List<String> processedUntil(BlockingQueue<String> processed, NovaEvent<?> last) throws Exception {
        List<String> ids = new ArrayList<>();
        do {
            String id = processed.poll(20, TimeUnit.SECONDS);
            assertThat(id).as("마지막 메시지까지 처리되지 않음").isNotNull();
            ids.add(id);
        } while (!ids.getLast().equals(last.eventId()));
        return ids;
    }

    private static NovaEvent<UserEvent.Registered> event() {
        return NovaEvent.of(UserTopic.REGISTERED, new UserEvent.Registered(
                UUID.randomUUID().toString(), "user@example.com", LocalDateTime.now()));
    }

    @Configuration(proxyBeanMethods = false)
    @ImportAutoConfiguration({NovaKafkaAutoConfiguration.class, NovaKafkaIdempotencyAutoConfiguration.class,
            KafkaAutoConfiguration.class, JacksonAutoConfiguration.class, DataSourceAutoConfiguration.class,
            DataSourceTransactionManagerAutoConfiguration.class, JdbcTemplateAutoConfiguration.class})
    static class TestApp {
        @Bean
        HandlerListener handlerListener(EventProcessHandler handler, JdbcTemplate jdbc) {
            jdbc.execute("CREATE TABLE tb_work (event_id VARCHAR(64))");
            return new HandlerListener(handler, jdbc);
        }

        @Bean
        AbstractListener abstractListener() {
            return new AbstractListener();
        }
    }

    /** EventProcessHandler를 쓰는 구독 (notification-service 방식) */
    static class HandlerListener {
        final BlockingQueue<String> processed = new LinkedBlockingQueue<>();
        volatile int failCount;
        private final EventProcessHandler handler;
        private final JdbcTemplate jdbc;

        HandlerListener(EventProcessHandler handler, JdbcTemplate jdbc) {
            this.handler = handler;
            this.jdbc = jdbc;
        }

        @KafkaListener(topics = TOPIC, groupId = "handler-group")
        public void onMessage(NovaEvent<UserEvent.Registered> event) {
            handler.handle(event, () -> {
                jdbc.update("INSERT INTO tb_work VALUES (?)", String.valueOf(event.eventId()));
                if (failCount-- > 0) {
                    throw new IllegalStateException("일부러 실패");
                }
                processed.add(String.valueOf(event.eventId()));
            });
        }

        String next() throws InterruptedException {
            return processed.poll(20, TimeUnit.SECONDS);
        }
    }

    /** AbstractEventConsumer를 상속한 구독 (user-service 방식) */
    static class AbstractListener extends AbstractEventConsumer<NovaEvent<UserEvent.Registered>> {
        final BlockingQueue<String> processed = new LinkedBlockingQueue<>();

        @KafkaListener(topics = TOPIC, groupId = "abstract-group")
        public void onMessage(NovaEvent<UserEvent.Registered> event) {
            handle(event);
        }

        @Override
        protected void onProcess(NovaEvent<UserEvent.Registered> event) {
            processed.add(String.valueOf(event.eventId()));
        }
    }
}
