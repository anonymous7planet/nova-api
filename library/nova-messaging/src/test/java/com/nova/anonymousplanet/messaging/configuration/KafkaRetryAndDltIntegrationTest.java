package com.nova.anonymousplanet.messaging.configuration;

import com.nova.anonymousplanet.messaging.consumer.EventProcessHandler;
import com.nova.anonymousplanet.messaging.event.NovaEvent;
import com.nova.anonymousplanet.messaging.producer.NovaEventPublisher;
import com.nova.anonymousplanet.messaging.schema.user.UserEvent;
import com.nova.anonymousplanet.messaging.topic.UserTopic;
import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationRegistry;
import io.micrometer.tracing.Tracer;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.boot.kafka.autoconfigure.KafkaAutoConfiguration;
import org.springframework.boot.micrometer.observation.autoconfigure.ObservationAutoConfiguration;
import org.springframework.boot.micrometer.tracing.autoconfigure.MicrometerTracingAutoConfiguration;
import org.springframework.boot.micrometer.tracing.opentelemetry.autoconfigure.OpenTelemetryTracingAutoConfiguration;
import org.springframework.boot.opentelemetry.autoconfigure.OpenTelemetrySdkAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.kafka.test.utils.KafkaTestUtils;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Queue;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 테스트용 Kafka를 띄워 발행 → 구독 → 재시도 → DLT 보관을 실제로 확인
 */
@SpringBootTest(classes = KafkaRetryAndDltIntegrationTest.TestApp.class, properties = {
        "spring.kafka.bootstrap-servers=${spring.embedded.kafka.brokers}",
        "spring.kafka.consumer.group-id=retry-test-group",
        "spring.kafka.consumer.auto-offset-reset=earliest",
        "nova.kafka.retry.initial-interval=50ms"
})
@EmbeddedKafka(partitions = 1, topics = {KafkaRetryAndDltIntegrationTest.TOPIC, KafkaRetryAndDltIntegrationTest.DLT})
class KafkaRetryAndDltIntegrationTest {

    static final String TOPIC = "nova.user.registration.v1";
    static final String DLT = TOPIC + "-dlt";

    @Autowired private NovaEventPublisher publisher;
    @Autowired private TestListener listener;
    @Autowired private EmbeddedKafkaBroker broker;
    @Autowired private ObservationRegistry observationRegistry;
    @Autowired private Tracer tracer;

    @BeforeEach
    void reset() {
        listener.attempts.set(0);
        listener.failCount = 0;
        listener.processed.clear();
        listener.traceIds.clear();
    }

    @Test
    @DisplayName("정상: 발행한 이벤트를 한 번에 처리한다")
    void success() throws Exception {
        NovaEvent<UserEvent.Registered> event = event();

        publisher.publish(event.topic(), event);

        assertThat(listener.processed.poll(20, TimeUnit.SECONDS)).isEqualTo(event);
        assertThat(listener.attempts).hasValue(1);
    }

    @Test
    @DisplayName("일시적 실패: 두 번 실패해도 재시도로 처리한다")
    void retryThenSuccess() throws Exception {
        listener.failCount = 2;
        NovaEvent<UserEvent.Registered> event = event();

        publisher.publish(event.topic(), event);

        assertThat(listener.processed.poll(20, TimeUnit.SECONDS)).isEqualTo(event);
        assertThat(listener.attempts).hasValue(3);
    }

    @Test
    @DisplayName("계속 실패: 첫 시도 + 재시도 3번 뒤 원본을 DLT에 보관하고, 다음 메시지를 처리한다")
    void exhaustedGoesToDlt() throws Exception {
        listener.failCount = 4;
        NovaEvent<UserEvent.Registered> failed = event();
        NovaEvent<UserEvent.Registered> next = event();

        try (Consumer<String, String> dlt = dltConsumer()) {
            publisher.publish(failed.topic(), failed);
            publisher.publish(next.topic(), next);

            ConsumerRecord<String, String> dead = KafkaTestUtils.getSingleRecord(dlt, DLT, Duration.ofSeconds(20));
            // JSON 객체 그대로여야 한다 (문자열로 한 번 더 감싸지지 않음)
            assertThat(dead.value()).startsWith("{").contains(failed.payload().userUuid());
            assertThat(new String(dead.headers().lastHeader(KafkaHeaders.DLT_ORIGINAL_TOPIC).value())).isEqualTo(TOPIC);
            assertThat(dead.headers().lastHeader(KafkaHeaders.DLT_EXCEPTION_MESSAGE)).isNotNull();
        }
        assertThat(listener.processed.poll(20, TimeUnit.SECONDS)).isEqualTo(next);
        assertThat(listener.attempts).hasValue(5);
    }

    @Test
    @DisplayName("추적: 발행한 요청의 trace id가 구독 처리와 재시도까지 이어진다")
    void traceContinuesToListener() throws Exception {
        listener.failCount = 1;
        NovaEvent<UserEvent.Registered> event = event();
        AtomicReference<String> publishedTrace = new AtomicReference<>();

        Observation.createNotStarted("test.request", observationRegistry).observe(() -> {
            publishedTrace.set(tracer.currentSpan().context().traceId());
            publisher.publish(event.topic(), event);
        });

        assertThat(listener.processed.poll(20, TimeUnit.SECONDS)).isEqualTo(event);
        assertThat(publishedTrace.get()).matches("[0-9a-f]{32}");
        assertThat(listener.traceIds).containsExactly(publishedTrace.get(), publishedTrace.get());
    }

    @Test
    @DisplayName("깨진 JSON: 재시도 없이 원본 그대로 DLT에 보관한다")
    void brokenJsonGoesToDltImmediately() {
        DefaultKafkaProducerFactory<String, String> factory = new DefaultKafkaProducerFactory<>(
                KafkaTestUtils.producerProps(broker), new StringSerializer(), new StringSerializer());
        try (Consumer<String, String> dlt = dltConsumer()) {
            new KafkaTemplate<>(factory).send(TOPIC, "{broken");

            assertThat(KafkaTestUtils.getSingleRecord(dlt, DLT, Duration.ofSeconds(20)).value()).isEqualTo("{broken");
            assertThat(listener.attempts).hasValue(0);
        } finally {
            factory.destroy();
        }
    }

    private static NovaEvent<UserEvent.Registered> event() {
        return NovaEvent.of(UserTopic.REGISTERED, new UserEvent.Registered(
                UUID.randomUUID().toString(), "user@example.com", LocalDateTime.now()));
    }

    /** DLT의 끝부터 읽어, 다른 테스트가 남긴 메시지와 섞이지 않게 한다 */
    private Consumer<String, String> dltConsumer() {
        Map<String, Object> props = KafkaTestUtils.consumerProps(broker, UUID.randomUUID().toString(), false);
        Consumer<String, String> consumer = new DefaultKafkaConsumerFactory<>(
                props, new StringDeserializer(), new StringDeserializer()).createConsumer();
        broker.consumeFromAnEmbeddedTopic(consumer, true, DLT);
        return consumer;
    }

    @Configuration(proxyBeanMethods = false)
    @ImportAutoConfiguration({NovaKafkaAutoConfiguration.class, KafkaAutoConfiguration.class, JacksonAutoConfiguration.class,
            ObservationAutoConfiguration.class, MicrometerTracingAutoConfiguration.class,
            OpenTelemetrySdkAutoConfiguration.class, OpenTelemetryTracingAutoConfiguration.class})
    static class TestApp {
        @Bean
        TestListener testListener(EventProcessHandler handler) {
            return new TestListener(handler);
        }
    }

    static class TestListener {
        final AtomicInteger attempts = new AtomicInteger();
        final BlockingQueue<NovaEvent<UserEvent.Registered>> processed = new LinkedBlockingQueue<>();
        final Queue<String> traceIds = new ConcurrentLinkedQueue<>();
        volatile int failCount;
        private final EventProcessHandler handler;

        TestListener(EventProcessHandler handler) {
            this.handler = handler;
        }

        @KafkaListener(topics = TOPIC)
        public void onMessage(NovaEvent<UserEvent.Registered> event) {
            handler.handle(event, () -> {
                traceIds.add(String.valueOf(MDC.get("traceId"))); // 로그에 찍히는 값
                if (attempts.incrementAndGet() <= failCount) {
                    throw new IllegalStateException("일부러 실패");
                }
                processed.add(event);
            });
        }
    }
}
