package com.nova.anonymousplanet.logging.configuration;

import com.nova.anonymousplanet.logging.filter.ReactiveMdcWebFilter;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.logging.configuration
 * fileName : NovaLoggingReactiveAutoConfiguration
 * author : Jinhong Min
 * date : 2026-12-10
 * description :
 * 리액티브(WebFlux) 앱의 MDC(로그 문맥) 필터 등록
 * 서비스가 ReactiveMdcWebFilter를 직접 등록하면 그것을 쓴다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-10      Jinhong Min      최초 생성 (FilterConfiguration에서 리액티브 설정 분리)
 * ==============================================
 */
@AutoConfiguration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.REACTIVE)
public class NovaLoggingReactiveAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public ReactiveMdcWebFilter reactiveMdcWebFilter() {
        return new ReactiveMdcWebFilter();
    }
}
