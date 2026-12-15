package com.nova.anonymousplanet.messaging.configuration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.messaging.configuration
 * fileName : NovaKafkaRetryProperties
 * author : Jinhong Min
 * date : 2026-12-15
 * description :
 * 구독 실패 시 재시도 설정 (기본: 1초 → 2초 → 4초 간격으로 3번)
 * 재시도하는 동안 같은 파티션의 다음 메시지는 기다린다.
 * 전체 대기 시간은 max.poll.interval.ms(기본 5분)보다 충분히 짧아야 한다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-15      Jinhong Min      최초 생성
 * ==============================================
 *
 * @param maxRetries      첫 시도 뒤 다시 시도하는 횟수 (0이면 바로 DLT로 보냄)
 * @param initialInterval 첫 재시도까지 기다리는 시간
 * @param multiplier      재시도마다 기다리는 시간을 늘리는 배수 (1 이상)
 * @param maxInterval     기다리는 시간의 상한
 */
@ConfigurationProperties("nova.kafka.retry")
public record NovaKafkaRetryProperties(
        @DefaultValue("3") int maxRetries,
        @DefaultValue("1s") Duration initialInterval,
        @DefaultValue("2") double multiplier,
        @DefaultValue("10s") Duration maxInterval
) {
    public NovaKafkaRetryProperties {
        if (maxRetries < 0) {
            throw new IllegalArgumentException("nova.kafka.retry.max-retries 는 0 이상이어야 합니다.");
        }
    }
}
