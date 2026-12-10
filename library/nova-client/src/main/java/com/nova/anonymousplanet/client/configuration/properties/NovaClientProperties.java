package com.nova.anonymousplanet.client.configuration.properties;

import feign.Logger;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.client.configuration.properties
 * fileName : NovaClientProperties
 * author : Jinhong Min
 * date : 2026-12-10
 * description :
 * 서비스 간 호출(Feign) 공통 설정 값 (prefix: nova.client)
 * - 설정 파일에 값이 없으면 아래 기본값을 사용한다.
 * - 특정 클라이언트만 다르게 하려면 spring.cloud.openfeign.client.config.{클라이언트 이름}.* 를 사용한다. (이 값보다 우선)
 * <pre>
 * nova:
 *   client:
 *     connect-timeout: 5s     # 연결 타임아웃
 *     read-timeout: 10s       # 응답 대기 타임아웃
 *     logger-level: basic     # none / basic / headers / full
 *     retry:
 *       enabled: true         # 조회(GET·HEAD·OPTIONS) 요청만 재시도
 *       max-attempts: 3       # 첫 시도를 포함한 총 시도 횟수
 *       period: 100ms         # 첫 재시도 대기 시간
 *       max-period: 1s        # 최대 재시도 대기 시간
 * </pre>
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-10      Jinhong Min      최초 생성
 * ==============================================
 */
@ConfigurationProperties(prefix = "nova.client")
public record NovaClientProperties(
        @DefaultValue("5s") Duration connectTimeout,
        @DefaultValue("10s") Duration readTimeout,
        @DefaultValue("BASIC") Logger.Level loggerLevel,
        @DefaultValue Retry retry
) {

    /**
     * 재시도 설정
     * 연결 실패처럼 Feign이 재시도 가능하다고 판단한 오류(RetryableException)에만 적용된다.
     */
    public record Retry(
            @DefaultValue("true") boolean enabled,
            @DefaultValue("3") int maxAttempts,
            @DefaultValue("100ms") Duration period,
            @DefaultValue("1s") Duration maxPeriod
    ) {
    }
}
