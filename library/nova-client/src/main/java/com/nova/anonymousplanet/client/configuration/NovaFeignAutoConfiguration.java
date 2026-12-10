package com.nova.anonymousplanet.client.configuration;

import com.nova.anonymousplanet.client.configuration.properties.NovaClientProperties;
import com.nova.anonymousplanet.client.retry.IdempotentOnlyRetryer;
import feign.Feign;
import feign.Logger;
import feign.Request;
import feign.Retryer;
import feign.codec.ErrorDecoder;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

import java.util.concurrent.TimeUnit;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.client.configuration
 * fileName : NovaFeignAutoConfiguration
 * author : Jinhong Min
 * date : 2026-03-15
 * description :
 * Feign Client 전역 공통 설정
 * - nova-client 의존성만 추가하면 켜지고(auto-configuration), 모든 @FeignClient에 기본값으로 적용된다.
 * - 서비스가 같은 타입의 빈(Retryer, Request.Options, Logger.Level, ErrorDecoder)을 직접 등록하면 그것을 쓴다.
 * - 값은 nova.client.* 설정으로 바꿀 수 있다. ({@link NovaClientProperties})
 * - 특정 클라이언트만 다르게 하려면 spring.cloud.openfeign.client.config.{클라이언트 이름}.* 를 사용한다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-03-15      Jinhong Min      최초 생성
 * 2026-12-10      Jinhong Min      모든 요청을 재시도하던 문제 수정(조회 요청만 재시도), 타임아웃 기본값 추가, 로그 레벨 기본값 FULL → BASIC
 * 2026-12-10      Jinhong Min      auto-configuration으로 전환 (FeignDefaultConfiguration → NovaFeignAutoConfiguration), NovaErrorDecoder 빈 등록 이동
 * ==============================================
 */
@AutoConfiguration
@ConditionalOnClass(Feign.class)
@EnableConfigurationProperties(NovaClientProperties.class)
public class NovaFeignAutoConfiguration {

    /**
     * Feign 오류 응답을 Nova 예외(RemoteServiceException 등)로 바꾼다.
     */
    @Bean
    @ConditionalOnMissingBean(ErrorDecoder.class)
    public NovaErrorDecoder novaErrorDecoder() {
        return new NovaErrorDecoder();
    }

    /**
     * Feign 로그 레벨 (기본 BASIC: 메서드·URL·상태 코드·소요 시간)
     * FULL은 요청·응답 본문까지 남기므로 개인정보·토큰이 로그에 남을 수 있다. 로컬에서만 사용한다.
     * 로그가 실제로 출력되려면 해당 Feign 클라이언트 패키지의 로그 레벨이 DEBUG여야 한다.
     */
    @Bean
    @ConditionalOnMissingBean
    public Logger.Level feignLoggerLevel(NovaClientProperties properties) {
        return properties.loggerLevel();
    }

    /**
     * 재시도 정책: 조회(GET·HEAD·OPTIONS) 요청만 재시도한다.
     * 저장·변경 요청을 재시도하면 상대 서비스에서 중복 실행될 수 있기 때문이다.
     */
    @Bean
    @ConditionalOnMissingBean
    public Retryer feignRetryer(NovaClientProperties properties) {
        NovaClientProperties.Retry retry = properties.retry();
        if (!retry.enabled() || retry.maxAttempts() <= 1) {
            return Retryer.NEVER_RETRY;
        }
        return new IdempotentOnlyRetryer(retry.period().toMillis(), retry.maxPeriod().toMillis(), retry.maxAttempts());
    }

    /**
     * 타임아웃: 상대 서비스가 응답하지 않을 때 호출한 쪽까지 오래 붙잡혀 멈추지 않도록 한다.
     */
    @Bean
    @ConditionalOnMissingBean
    public Request.Options feignRequestOptions(NovaClientProperties properties) {
        return new Request.Options(
                properties.connectTimeout().toMillis(), TimeUnit.MILLISECONDS,
                properties.readTimeout().toMillis(), TimeUnit.MILLISECONDS,
                true
        );
    }
}
