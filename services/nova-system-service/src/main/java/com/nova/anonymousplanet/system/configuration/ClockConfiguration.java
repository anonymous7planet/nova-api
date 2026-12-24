package com.nova.anonymousplanet.system.configuration;

import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.system.configuration
 * fileName : ClockConfiguration
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 현재 시각 (테스트에서 바꿔 끼울 수 있게 빈으로 둔다)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
@Configuration
public class ClockConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public Clock clock() {
        return Clock.systemDefaultZone();
    }
}
