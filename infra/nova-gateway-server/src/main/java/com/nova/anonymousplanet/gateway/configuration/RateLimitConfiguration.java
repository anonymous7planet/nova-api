package com.nova.anonymousplanet.gateway.configuration;

import com.nova.anonymousplanet.gateway.configuration.properties.NovaGatewayRateLimitProperties;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.cloud.gateway.filter.ratelimit.RedisRateLimiter;
import org.springframework.cloud.gateway.support.ConfigurationService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;

import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.gateway.configuration
 * fileName : RateLimitConfiguration
 * author : Jinhong Min
 * date : 2026-12-15
 * description :
 * 요청 수 제한 설정. 횟수 계산은 Spring Cloud Gateway 표준 RedisRateLimiter(토큰 버킷)를 쓴다.
 * - Redis 에서 세므로 게이트웨이를 여러 대 띄워도 횟수를 함께 센다.
 * - 토큰 버킷: 토큰이 조금씩 채워지는 통. 요청마다 토큰을 꺼내고, 모자라면 거절한다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-15      Jinhong Min      최초 생성
 * ==============================================
 */
@Configuration
@EnableConfigurationProperties(NovaGatewayRateLimitProperties.class)
public class RateLimitConfiguration {

    /** 로그인·가입 제한 이름 (Redis 키에 들어간다) */
    public static final String AUTH = "auth";

    /** 그 밖의 요청 제한 이름 (Redis 키에 들어간다) */
    public static final String API = "api";

    @Bean
    public RedisRateLimiter redisRateLimiter(ReactiveStringRedisTemplate redisTemplate,
                                             @Qualifier(RedisRateLimiter.REDIS_SCRIPT_NAME) RedisScript<List<Long>> script,
                                             ConfigurationService configurationService,
                                             NovaGatewayRateLimitProperties properties) {
        RedisRateLimiter limiter = new RedisRateLimiter(redisTemplate, script, configurationService);
        // 표준 X-RateLimit-* 헤더는 토큰 단위라 요청 수와 달라 헷갈린다. 대신 RateLimitFilter 가 Retry-After 를 보낸다
        limiter.setIncludeHeaders(false);
        limiter.getConfig().put(AUTH, toConfig(properties.auth().requests(), properties.auth().seconds()));
        limiter.getConfig().put(API, toConfig(properties.api().requests(), properties.api().seconds()));
        return limiter;
    }

    /**
     * "seconds 초에 requests 번"을 토큰 버킷 값으로 바꾼다.
     * RedisRateLimiter 는 1초 단위 정수만 받으므로, 1초에 토큰 requests 개를 채우고 요청 하나에 토큰 seconds 개를 쓰게 한다.
     * 예) 60초에 10번 → 1초에 10개 채움, 요청마다 60개 사용, 통 크기 600개(= 요청 10번)
     */
    static RedisRateLimiter.Config toConfig(int requests, int seconds) {
        return new RedisRateLimiter.Config()
                .setReplenishRate(requests)
                .setBurstCapacity((long) requests * seconds)
                .setRequestedTokens(seconds);
    }
}
