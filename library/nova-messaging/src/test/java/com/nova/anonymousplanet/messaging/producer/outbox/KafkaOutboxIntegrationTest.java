package com.nova.anonymousplanet.messaging.producer.outbox;

import static org.assertj.core.api.Assertions.assertThat;

import com.nova.anonymousplanet.messaging.configuration.NovaKafkaAutoConfiguration;
import com.nova.anonymousplanet.messaging.configuration.NovaKafkaOutboxAutoConfiguration;
import com.nova.anonymousplanet.messaging.event.NovaEvent;
import com.nova.anonymousplanet.messaging.support.TestEvent;
import com.nova.anonymousplanet.messaging.support.TestTopic;
import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.header.Header;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.DataSourceTransactionManagerAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.JdbcTemplateAutoConfiguration;
import org.springframework.boot.kafka.autoconfigure.KafkaAutoConfiguration;
import org.springframework.boot.micrometer.tracing.opentelemetry.autoconfigure.OpenTelemetryTracingAutoConfiguration;
import org.springframework.boot.opentelemetry.autoconfigure.OpenTelemetrySdkAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 테스트용 Kafka로 확인: 저장한 이벤트가 자동으로 보내지고, 구독하는 쪽이 지금과 같은 방법으로 읽을 수 있다
 */
@SpringBootTest(classes = KafkaOutboxIntegrationTest.TestApp.class, properties = {
        "spring.kafka.bootstrap-servers=${spring.embedded.kafka.brokers}",
        "spring.kafka.consumer.auto-offset-reset=earliest",
        "spring.datasource.url=jdbc:h2:mem:outbox;MODE=MySQL;DB_CLOSE_DELAY=-1;INIT=RUNSCRIPT FROM 'classpath:nova/messaging/outbox-event.sql'",
        "nova.kafka.outbox.enabled=true",
        "nova.kafka.outbox.poll-interval=100ms"
})
@EmbeddedKafka(partitions = 1, topics = KafkaOutboxIntegrationTest.TOPIC)
class KafkaOutboxIntegrationTest {

    static final String TOPIC = "nova.test.create.v1";

    @Autowired private OutboxEventPublisher publisher;
    @Autowired private PlatformTransactionManager transactionManager;
    @Autowired private Tracer tracer;
    @Autowired private Listener listener;

    @Test
    @DisplayName("저장한 이벤트가 Kafka로 가고, 원래 요청의 추적 번호가 이어진다")
    void deliversEventWithOriginalTrace() throws Exception {
        NovaEvent<TestEvent> event = NovaEvent.of(TestTopic.CREATED, new TestEvent("id", "user@example.com",
                LocalDateTime.of(2026, 12, 23, 10, 0)));
        Span request = tracer.nextSpan().start();
        try (Tracer.SpanInScope ignored = tracer.withSpan(request)) {
            new TransactionTemplate(transactionManager).executeWithoutResult(status -> publisher.publish(event));
        } finally {
            request.end();
        }

        Received received = listener.received.poll(20, TimeUnit.SECONDS);
        assertThat(received).isNotNull();
        assertThat(received.event()).isEqualTo(event);
        assertThat(received.traceParent()).contains(request.context().traceId());
    }

    record Received(NovaEvent<TestEvent> event, String traceParent) {
    }

    static class Listener {
        final BlockingQueue<Received> received = new LinkedBlockingQueue<>();

        @KafkaListener(topics = TOPIC, groupId = "outbox-test")
        public void onMessage(NovaEvent<TestEvent> event, ConsumerRecord<?, ?> message) {
            Header traceParent = message.headers().lastHeader("traceparent");
            received.add(new Received(event, traceParent == null ? null : new String(traceParent.value(), StandardCharsets.UTF_8)));
        }
    }

    @Configuration(proxyBeanMethods = false)
    @ImportAutoConfiguration({NovaKafkaAutoConfiguration.class, NovaKafkaOutboxAutoConfiguration.class,
            KafkaAutoConfiguration.class, JacksonAutoConfiguration.class, DataSourceAutoConfiguration.class,
            DataSourceTransactionManagerAutoConfiguration.class, JdbcTemplateAutoConfiguration.class,
            OpenTelemetrySdkAutoConfiguration.class, OpenTelemetryTracingAutoConfiguration.class})
    static class TestApp {
        @Bean
        Listener listener() {
            return new Listener();
        }
    }
}
