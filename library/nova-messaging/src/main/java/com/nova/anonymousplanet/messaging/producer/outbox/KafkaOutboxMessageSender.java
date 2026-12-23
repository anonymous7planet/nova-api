package com.nova.anonymousplanet.messaging.producer.outbox;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.messaging.producer.outbox
 * fileName : KafkaOutboxMessageSender
 * author : Jinhong Min
 * date : 2026-12-23
 * description :
 * 편지함의 이벤트를 Kafka로 보낸다.
 * - 이미 JSON 문자열이므로 문자열 그대로 보낸다 (공통 KafkaTemplate으로 보내면 JSON으로 한 번 더 감싸진다)
 * - 재시도는 편지함이 하므로 Kafka가 꺼져 있으면 오래 기다리지 않고 실패한다
 * - acks=all: Kafka가 확실히 저장한 뒤에만 성공으로 본다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-23      Jinhong Min      최초 생성
 * ==============================================
 */
public class KafkaOutboxMessageSender implements OutboxMessageSender, DisposableBean {

    /** 연결을 기다리는 시간과 응답을 기다리는 시간의 상한 (각각) */
    static final Duration TIMEOUT = Duration.ofSeconds(10);

    private final DefaultKafkaProducerFactory<String, String> producerFactory;
    private final KafkaTemplate<String, String> kafkaTemplate;

    public KafkaOutboxMessageSender(Map<String, Object> producerProperties) {
        Map<String, Object> config = new HashMap<>(producerProperties);
        config.put(ProducerConfig.ACKS_CONFIG, "all");
        config.put(ProducerConfig.LINGER_MS_CONFIG, 0); // 한 건씩 응답을 확인하므로 모아 보내려고 기다릴 필요가 없다
        config.put(ProducerConfig.MAX_BLOCK_MS_CONFIG, (int) TIMEOUT.toMillis());
        config.put(ProducerConfig.REQUEST_TIMEOUT_MS_CONFIG, (int) TIMEOUT.toMillis() / 2);
        config.put(ProducerConfig.DELIVERY_TIMEOUT_MS_CONFIG, (int) TIMEOUT.toMillis());
        this.producerFactory = new DefaultKafkaProducerFactory<>(config, new StringSerializer(), new StringSerializer());
        // observation은 켜지 않는다. 켜면 전송 스레드의 새 추적 번호가 저장해 둔 traceparent를 덮어쓴다
        this.kafkaTemplate = new KafkaTemplate<>(producerFactory);
    }

    @Override
    public void send(OutboxMessage message) throws Exception {
        ProducerRecord<String, String> producerRecord = new ProducerRecord<>(message.topic(), message.payload());
        if (message.traceParent() != null) {
            producerRecord.headers().add(OutboxTraceParent.HEADER, message.traceParent().getBytes(StandardCharsets.UTF_8));
        }
        kafkaTemplate.send(producerRecord).get(TIMEOUT.toSeconds() + 1, TimeUnit.SECONDS);
    }

    @Override
    public void destroy() {
        producerFactory.destroy();
    }
}
