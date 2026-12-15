package com.nova.anonymousplanet.messaging.configuration;

import com.nova.anonymousplanet.messaging.consumer.EventProcessHandler;
import com.nova.anonymousplanet.messaging.producer.NovaEventPublisher;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.boot.kafka.autoconfigure.KafkaAutoConfiguration;
import org.springframework.boot.context.annotation.ImportCandidates;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;
import org.springframework.kafka.listener.CommonErrorHandler;
import org.springframework.kafka.support.converter.StringJacksonJsonMessageConverter;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.messaging.configuration
 * fileName : NovaKafkaAutoConfigurationTest
 * author : Jinhong Min
 * date : 2026-12-10
 * description :
 * Kafka 공통 설정이 Boot 기본 Kafka 설정보다 우선하고,
 * 서비스가 직접 등록한 빈은 덮어쓰지 않는지 검증 (브로커에 연결하지 않는다)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-10      Jinhong Min      최초 생성
 * ==============================================
 */
class NovaKafkaAutoConfigurationTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(
                    NovaKafkaAutoConfiguration.class,
                    KafkaAutoConfiguration.class,
                    JacksonAutoConfiguration.class))
            .withPropertyValues("spring.kafka.bootstrap-servers=test-broker:9092");

    @Test
    @DisplayName("Boot 기본 Kafka 빈 대신 Nova 설정(JSON 발행, 문자열 구독 + JSON 변환)을 쓴다")
    void novaBeansWinOverBootDefaults() {
        runner.run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).hasSingleBean(ProducerFactory.class);
            assertThat(context).hasBean("producerFactory");
            assertThat(context).doesNotHaveBean("kafkaProducerFactory");
            assertThat(context).hasBean("consumerFactory");
            assertThat(context).doesNotHaveBean("kafkaConsumerFactory");

            DefaultKafkaProducerFactory<?, ?> producerFactory = context.getBean(DefaultKafkaProducerFactory.class);
            assertThat(producerFactory.getConfigurationProperties())
                    .containsEntry("bootstrap.servers", List.of("test-broker:9092"));

            DefaultKafkaConsumerFactory<?, ?> consumerFactory = context.getBean(DefaultKafkaConsumerFactory.class);
            assertThat(consumerFactory.getConfigurationProperties())
                    .containsEntry("bootstrap.servers", List.of("test-broker:9092"));

            ConcurrentKafkaListenerContainerFactory<?, ?> listenerFactory =
                    context.getBean("kafkaListenerContainerFactory", ConcurrentKafkaListenerContainerFactory.class);
            assertThat(listenerFactory.getConsumerFactory()).isSameAs(consumerFactory);
            assertThat(ReflectionTestUtils.getField(listenerFactory, "recordMessageConverter"))
                    .isInstanceOf(StringJacksonJsonMessageConverter.class);
        });
    }

    @Test
    @DisplayName("이벤트 발행기와 구독 공통 처리기를 등록한다")
    void publisherAndHandler() {
        runner.run(context -> {
            assertThat(context).hasSingleBean(NovaEventPublisher.class);
            assertThat(context).hasSingleBean(EventProcessHandler.class);
        });
    }

    @Test
    @DisplayName("구독 처리기는 로직을 실행하고, 실패하면 예외를 다시 던진다")
    void eventProcessHandler() {
        runner.run(context -> {
            EventProcessHandler handler = context.getBean(EventProcessHandler.class);
            AtomicBoolean executed = new AtomicBoolean();
            handler.handle("event", () -> executed.set(true));
            assertThat(executed).isTrue();

            assertThatThrownBy(() -> handler.handle("event", () -> {
                throw new IllegalStateException("fail");
            })).isInstanceOf(IllegalStateException.class);
        });
    }

    @Test
    @DisplayName("서비스가 KafkaTemplate을 직접 등록하면 그것을 쓰고, 발행기도 그것으로 보낸다")
    @SuppressWarnings("unchecked")
    void customKafkaTemplateWins() {
        KafkaTemplate<String, Object> custom = mock(KafkaTemplate.class);
        runner.withBean("customKafkaTemplate", KafkaTemplate.class, () -> custom)
                .run(context -> {
                    assertThat(context.getBean(KafkaTemplate.class)).isSameAs(custom);
                    assertThat(ReflectionTestUtils.getField(context.getBean(NovaEventPublisher.class), "kafkaTemplate"))
                            .isSameAs(custom);
                });
    }

    @Test
    @DisplayName("spring.kafka.* 설정을 따르고, 에러 처리기를 리스너에 연결한다")
    void kafkaPropertiesAndErrorHandler() {
        runner.withPropertyValues(
                "spring.kafka.consumer.auto-offset-reset=earliest",
                "spring.kafka.producer.acks=all",
                "spring.kafka.listener.concurrency=2").run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context.getBean(DefaultKafkaConsumerFactory.class).getConfigurationProperties())
                    .containsEntry("auto.offset.reset", "earliest");
            assertThat(context.getBean(DefaultKafkaProducerFactory.class).getConfigurationProperties())
                    .containsEntry("acks", "all");

            Object listenerFactory = context.getBean("kafkaListenerContainerFactory");
            assertThat(ReflectionTestUtils.getField(listenerFactory, "concurrency")).isEqualTo(2);
            assertThat(ReflectionTestUtils.getField(listenerFactory, "commonErrorHandler"))
                    .isSameAs(context.getBean(CommonErrorHandler.class));
            // DLT 전용 발행기가 있어도 기본 KafkaTemplate 주입은 헷갈리지 않는다
            assertThat(ReflectionTestUtils.getField(context.getBean(NovaEventPublisher.class), "kafkaTemplate"))
                    .isSameAs(context.getBean("kafkaTemplate"));
        });
    }

    @Test
    @DisplayName("서비스가 에러 처리기를 직접 등록하면 그것을 쓴다")
    void customErrorHandlerWins() {
        CommonErrorHandler custom = mock(CommonErrorHandler.class);
        runner.withBean(CommonErrorHandler.class, () -> custom).run(context -> {
            assertThat(context).doesNotHaveBean("novaKafkaErrorHandler");
            assertThat(ReflectionTestUtils.getField(context.getBean("kafkaListenerContainerFactory"), "commonErrorHandler"))
                    .isSameAs(custom);
        });
    }

    @Test
    @DisplayName("재시도 횟수가 음수면 시작에 실패한다")
    void negativeRetriesFail() {
        runner.withPropertyValues("nova.kafka.retry.max-retries=-1")
                .run(context -> assertThat(context).hasFailed());
    }

    @Test
    @DisplayName("imports 파일에 NovaKafkaAutoConfiguration이 등록되어 있다")
    void registeredInImportsFile() {
        assertThat(ImportCandidates.load(AutoConfiguration.class, getClass().getClassLoader()))
                .contains(NovaKafkaAutoConfiguration.class.getName());
    }
}
