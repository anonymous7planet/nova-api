package com.nova.anonymousplanet.messaging.configuration;

import com.nova.anonymousplanet.messaging.consumer.EventProcessHandler;
import com.nova.anonymousplanet.messaging.consumer.idempotency.IdempotentEventExecutor;
import com.nova.anonymousplanet.messaging.producer.EmailEventProducer;
import com.nova.anonymousplanet.messaging.producer.NovaEventPublisher;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.apache.kafka.common.TopicPartition;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.boot.kafka.autoconfigure.ConcurrentKafkaListenerContainerFactoryConfigurer;
import org.springframework.boot.kafka.autoconfigure.KafkaAutoConfiguration;
import org.springframework.boot.kafka.autoconfigure.KafkaProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.kafka.annotation.EnableKafka;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;
import org.springframework.kafka.listener.CommonErrorHandler;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.converter.RecordMessageConverter;
import org.springframework.kafka.support.converter.StringJacksonJsonMessageConverter;
import org.springframework.kafka.support.serializer.JacksonJsonSerializer;
import org.springframework.util.backoff.ExponentialBackOff;
import tools.jackson.databind.json.JsonMapper;

import java.util.Map;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.messaging.configuration
 * fileName : NovaKafkaAutoConfiguration
 * author : Jinhong Min
 * date : 2026-02-03
 * description :
 * Kafka 이벤트 발행·구독 공통 설정
 * - 발행: 값은 JSON으로 직렬화한다 (스프링 JsonMapper 사용)
 * - 구독: 값은 문자열로 읽고, @KafkaListener 파라미터 타입에 맞게 JSON을 변환한다
 * - 구독 실패: 간격을 늘려 가며 재시도하고, 끝내 실패하면 "원래토픽-dlt"에 원본을 보관한다
 * - spring.kafka.* 설정을 모두 따른다. 단, 직렬화 방식은 여기서 정한다
 * - 추적: 메시지 헤더 traceparent로 발행한 요청과 구독 처리가 같은 trace id로 이어진다
 * - {@link NovaEventPublisher}(이벤트 발행), {@link EventProcessHandler}(구독 공통 로그·예외 처리)를 등록한다
 * Boot 기본 Kafka 설정보다 먼저 등록되어 Boot 기본 빈 대신 이 빈이 쓰인다.
 * 서비스가 같은 타입(또는 이름)의 빈을 직접 등록하면 그것을 쓴다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-02-03      Jinhong Min      최초 생성 (KafkaConfiguration)
 * 2026-12-10      Jinhong Min      auto-configuration으로 전환, 발행기·구독 처리기를 빈으로 등록
 * 2026-12-14      Jinhong Min      Spring Boot 4 / Jackson 3 전환: JacksonJsonSerializer, StringJacksonJsonMessageConverter
 * 2026-12-15      Jinhong Min      재시도·DLT 추가, spring.kafka.* 설정을 모두 읽도록 변경
 * 2026-12-15      Jinhong Min      발행·구독에 분산 추적(Observation) 연결
 * ==============================================
 */
@AutoConfiguration(before = KafkaAutoConfiguration.class, after = JacksonAutoConfiguration.class)
@ConditionalOnClass(KafkaTemplate.class)
@EnableKafka
@EnableConfigurationProperties({KafkaProperties.class, NovaKafkaRetryProperties.class})
public class NovaKafkaAutoConfiguration {

    /** 끝내 실패한 메시지를 보관하는 토픽(DLT)의 접미사 */
    public static final String DLT_SUFFIX = "-dlt";

    private static final String DLT_TEMPLATE = "novaDeadLetterKafkaTemplate";

    @Bean
    @ConditionalOnMissingBean(ProducerFactory.class)
    public ProducerFactory<String, Object> producerFactory(KafkaProperties kafkaProperties,
                                                           JsonMapper jsonMapper) {
        Map<String, Object> config = kafkaProperties.buildProducerProperties();
        config.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        config.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, JacksonJsonSerializer.class);

        return new DefaultKafkaProducerFactory<>(config, new StringSerializer(), new JacksonJsonSerializer<>(jsonMapper));
    }

    @Bean
    @ConditionalOnMissingBean(KafkaTemplate.class)
    public KafkaTemplate<String, Object> kafkaTemplate(ProducerFactory<String, Object> producerFactory) {
        KafkaTemplate<String, Object> template = new KafkaTemplate<>(producerFactory);
        template.setObservationEnabled(true); // 메시지 헤더에 traceparent를 붙인다
        return template;
    }

    /**
     * 값은 문자열로 읽는다. JSON 변환은 messageConverter가 리스너 파라미터 타입을 보고 한다.
     */
    @Bean
    @ConditionalOnMissingBean(ConsumerFactory.class)
    public ConsumerFactory<String, Object> consumerFactory(KafkaProperties kafkaProperties) {
        Map<String, Object> config = kafkaProperties.buildConsumerProperties();
        config.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        // 여기서 String으로 읽어야 MessageConverter가 정상 작동함
        config.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);

        return new DefaultKafkaConsumerFactory<>(config);
    }

    @Bean
    @ConditionalOnMissingBean(RecordMessageConverter.class)
    public RecordMessageConverter messageConverter(JsonMapper jsonMapper) {
        return new StringJacksonJsonMessageConverter(jsonMapper);
    }

    /**
     * DLT 전용 발행기. 읽은 문자열을 그대로 보낸다.
     * (기본 KafkaTemplate으로 보내면 JSON 문자열이 한 번 더 JSON으로 감싸진다)
     * defaultCandidate = false: 서비스가 KafkaTemplate을 주입받을 때는 이 빈이 후보가 되지 않는다.
     */
    @Bean(name = DLT_TEMPLATE, defaultCandidate = false)
    @ConditionalOnMissingBean(CommonErrorHandler.class)
    public KafkaTemplate<String, String> novaDeadLetterKafkaTemplate(KafkaProperties kafkaProperties) {
        return new KafkaTemplate<>(new DefaultKafkaProducerFactory<>(
                kafkaProperties.buildProducerProperties(), new StringSerializer(), new StringSerializer()));
    }

    /**
     * 구독 실패 공통 처리
     * - 간격을 늘려 가며 재시도한다 (nova.kafka.retry.*)
     * - 끝내 실패하면 "원래토픽-dlt"에 원본과 실패 이유(헤더)를 보관하고 다음 메시지로 넘어간다
     * - JSON 변환 오류처럼 다시 해도 소용없는 예외는 재시도 없이 바로 DLT로 보낸다 (DefaultErrorHandler 기본 분류)
     * - DLT 저장에 실패하면 메시지를 넘기지 않고 다시 처리하므로 잃어버리지 않는다
     */
    @Bean
    @ConditionalOnMissingBean(CommonErrorHandler.class)
    public DefaultErrorHandler novaKafkaErrorHandler(
            @Qualifier(DLT_TEMPLATE) KafkaTemplate<String, String> deadLetterTemplate,
            NovaKafkaRetryProperties retry) {

        // 파티션 -1: DLT의 파티션 수가 원래 토픽과 달라도 되도록 Kafka가 정하게 한다
        DeadLetterPublishingRecoverer recoverer = new DeadLetterPublishingRecoverer(deadLetterTemplate,
                (message, exception) -> new TopicPartition(message.topic() + DLT_SUFFIX, -1));

        ExponentialBackOff backOff = new ExponentialBackOff(retry.initialInterval().toMillis(), retry.multiplier());
        backOff.setMaxInterval(retry.maxInterval().toMillis());
        backOff.setMaxAttempts(retry.maxRetries());

        return new DefaultErrorHandler(recoverer, backOff);
    }

    /**
     * 빈 이름이 "kafkaListenerContainerFactory"여야 @KafkaListener가 기본으로 사용한다.
     * Boot의 configurer가 spring.kafka.listener.* 설정, 메시지 변환기, 에러 처리기를 적용한다.
     */
    @Bean
    @ConditionalOnMissingBean(name = "kafkaListenerContainerFactory")
    @SuppressWarnings({"unchecked", "rawtypes"})
    public ConcurrentKafkaListenerContainerFactory<Object, Object> kafkaListenerContainerFactory(
            ConcurrentKafkaListenerContainerFactoryConfigurer configurer,
            ConsumerFactory consumerFactory,
            RecordMessageConverter messageConverter,
            CommonErrorHandler errorHandler) {

        ConcurrentKafkaListenerContainerFactory<Object, Object> factory = new ConcurrentKafkaListenerContainerFactory<>();
        configurer.configure(factory, consumerFactory);
        // @KafkaListener의 파라미터를 보고 변환해주는 핵심 설정
        factory.setRecordMessageConverter(messageConverter);
        factory.setCommonErrorHandler(errorHandler);
        factory.getContainerProperties().setObservationEnabled(true); // 메시지의 traceparent를 이어받는다
        return factory;
    }

    @Bean
    @ConditionalOnMissingBean
    public NovaEventPublisher novaEventPublisher(KafkaTemplate<String, Object> kafkaTemplate) {
        return new NovaEventPublisher(kafkaTemplate);
    }

    @Bean
    @ConditionalOnMissingBean
    public EmailEventProducer emailEventProducer(NovaEventPublisher novaEventPublisher) {
        return new EmailEventProducer(novaEventPublisher);
    }

    @Bean
    @ConditionalOnMissingBean
    public EventProcessHandler eventProcessHandler(ObjectProvider<IdempotentEventExecutor> idempotentEventExecutor) {
        return new EventProcessHandler(idempotentEventExecutor.getIfAvailable()); // DB가 없는 서비스는 중복 확인 없이 처리
    }
}
