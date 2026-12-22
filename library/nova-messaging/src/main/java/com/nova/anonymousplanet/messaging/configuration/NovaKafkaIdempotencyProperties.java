package com.nova.anonymousplanet.messaging.configuration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.messaging.configuration
 * fileName : NovaKafkaIdempotencyProperties
 * author : Jinhong Min
 * date : 2026-12-15
 * description :
 * Kafka 중복 처리 방지 설정
 *
 * @param enabled          중복 처리 방지 사용 여부
 * @param retention        처리 기록 보관 기간. Kafka의 메시지 보관 기간(기본 7일)보다 짧으면 오래된 메시지의 중복을 놓칠 수 있다
 * @param initializeSchema 시작할 때 tb_processed_event 표를 자동으로 만들지 여부 (로컬·docker용)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-15      Jinhong Min      최초 생성
 * ==============================================
 */
@ConfigurationProperties("nova.kafka.idempotency")
public record NovaKafkaIdempotencyProperties(
        @DefaultValue("true") boolean enabled,
        @DefaultValue("7d") Duration retention,
        @DefaultValue("false") boolean initializeSchema
) {
    public NovaKafkaIdempotencyProperties {
        if (retention.isNegative() || retention.isZero()) {
            throw new IllegalArgumentException("nova.kafka.idempotency.retention 은 0보다 커야 합니다.");
        }
    }
}
