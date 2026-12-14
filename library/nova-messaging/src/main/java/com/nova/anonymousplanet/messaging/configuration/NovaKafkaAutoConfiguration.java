package com.nova.anonymousplanet.messaging.configuration;

import com.nova.anonymousplanet.messaging.consumer.EventProcessHandler;
import com.nova.anonymousplanet.messaging.producer.NovaEventPublisher;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.boot.kafka.autoconfigure.KafkaAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.kafka.annotation.EnableKafka;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;
import org.springframework.kafka.support.converter.RecordMessageConverter;
import org.springframework.kafka.support.converter.StringJacksonJsonMessageConverter;
import org.springframework.kafka.support.serializer.JacksonJsonSerializer;
import tools.jackson.databind.json.JsonMapper;

import java.util.HashMap;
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
 * - {@link NovaEventPublisher}(이벤트 발행), {@link EventProcessHandler}(구독 공통 로그·예외 처리)를 등록한다
 * Boot 기본 Kafka 설정보다 먼저 등록되어 Boot 기본 빈 대신 이 빈이 쓰인다.
 * 서비스가 같은 타입(또는 이름)의 빈을 직접 등록하면 그것을 쓴다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-02-03      Jinhong Min      최초 생성 (KafkaConfiguration)
 * 2026-12-10      Jinhong Min      auto-configuration으로 전환, 발행기·구독 처리기를 빈으로 등록
 * 2026-12-14      Jinhong Min      Spring Boot 4 / Jackson 3 전환: JacksonJsonSerializer, StringJacksonJsonMessageConverter
 * ==============================================
 */
@AutoConfiguration(before = KafkaAutoConfiguration.class, after = JacksonAutoConfiguration.class)
@ConditionalOnClass(KafkaTemplate.class)
@EnableKafka
public class NovaKafkaAutoConfiguration {

    private static final String BOOTSTRAP_SERVERS = "${spring.kafka.bootstrap-servers:localhost:9092}";

    @Bean
    @ConditionalOnMissingBean(ProducerFactory.class)
    public ProducerFactory<String, Object> producerFactory(@Value(BOOTSTRAP_SERVERS) String bootstrapServers,
                                                           JsonMapper jsonMapper) {
        Map<String, Object> config = new HashMap<>();
        config.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        config.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        config.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, JacksonJsonSerializer.class);

        return new DefaultKafkaProducerFactory<>(config, new StringSerializer(), new JacksonJsonSerializer<>(jsonMapper));
    }

    @Bean
    @ConditionalOnMissingBean(KafkaTemplate.class)
    public KafkaTemplate<String, Object> kafkaTemplate(ProducerFactory<String, Object> producerFactory) {
        return new KafkaTemplate<>(producerFactory);
    }

    /**
     * 값은 문자열로 읽는다. JSON 변환은 messageConverter가 리스너 파라미터 타입을 보고 한다.
     */
    @Bean
    @ConditionalOnMissingBean(ConsumerFactory.class)
    public ConsumerFactory<String, Object> consumerFactory(@Value(BOOTSTRAP_SERVERS) String bootstrapServers) {
        Map<String, Object> config = new HashMap<>();
        config.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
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
     * 빈 이름이 "kafkaListenerContainerFactory"여야 @KafkaListener가 기본으로 사용한다.
     */
    @Bean
    @ConditionalOnMissingBean(name = "kafkaListenerContainerFactory")
    public ConcurrentKafkaListenerContainerFactory<String, Object> kafkaListenerContainerFactory(
            ConsumerFactory<String, Object> consumerFactory,
            RecordMessageConverter messageConverter) {

        ConcurrentKafkaListenerContainerFactory<String, Object> factory = new ConcurrentKafkaListenerContainerFactory<>();
        factory.setConsumerFactory(consumerFactory);
        // @KafkaListener의 파라미터를 보고 변환해주는 핵심 설정
        factory.setRecordMessageConverter(messageConverter);
        return factory;
    }

    @Bean
    @ConditionalOnMissingBean
    public NovaEventPublisher novaEventPublisher(KafkaTemplate<String, Object> kafkaTemplate) {
        return new NovaEventPublisher(kafkaTemplate);
    }

    @Bean
    @ConditionalOnMissingBean
    public EventProcessHandler eventProcessHandler() {
        return new EventProcessHandler();
    }
}
