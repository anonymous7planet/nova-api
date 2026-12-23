package com.nova.anonymousplanet.messaging.configuration;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.messaging.configuration
 * fileName : NovaKafkaOutboxProperties
 * author : Jinhong Min
 * date : 2026-12-23
 * description :
 * Outbox(보낼 편지함) 설정
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-23      Jinhong Min      최초 생성
 * ==============================================
 *
 * @param enabled          Outbox 사용 여부. 켜려면 서비스 DB에 tb_outbox_event 표가 있어야 한다
 * @param pollInterval     편지함을 확인하는 간격
 * @param batchSize        한 번 확인할 때 보내는 최대 건수
 * @param maxRetryInterval 실패했을 때 다시 보내는 간격의 상한
 */
@ConfigurationProperties("nova.kafka.outbox")
public record NovaKafkaOutboxProperties(
        @DefaultValue("false") boolean enabled,
        @DefaultValue("1s") Duration pollInterval,
        @DefaultValue("100") int batchSize,
        @DefaultValue("5m") Duration maxRetryInterval
) {
    public NovaKafkaOutboxProperties {
        if (pollInterval.toMillis() < 1) {
            throw new IllegalArgumentException("nova.kafka.outbox.poll-interval 은 1ms 이상이어야 합니다.");
        }
        if (batchSize < 1) {
            throw new IllegalArgumentException("nova.kafka.outbox.batch-size 는 1 이상이어야 합니다.");
        }
        if (maxRetryInterval.isNegative() || maxRetryInterval.isZero()) {
            throw new IllegalArgumentException("nova.kafka.outbox.max-retry-interval 은 0보다 커야 합니다.");
        }
    }
}
