package com.nova.anonymousplanet.gateway.configuration;

import com.nova.anonymousplanet.gateway.configuration.properties.NovaGatewayRateLimitProperties;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.cloud.gateway.filter.ratelimit.RedisRateLimiter;
import org.springframework.context.annotation.Configuration;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 요청 수 제한 설정 값 읽기와 토큰 버킷 값 계산 확인
 */
class RateLimitConfigurationTest {

    @Configuration
    @EnableConfigurationProperties(NovaGatewayRateLimitProperties.class)
    static class PropertiesOnly {
    }

    private final ApplicationContextRunner runner = new ApplicationContextRunner().withUserConfiguration(PropertiesOnly.class);

    @Test
    @DisplayName("60초에 10번: 통에 요청 10번만큼 담기고, 6초마다 한 번씩 다시 할 수 있다")
    void tenPerMinute() {
        RedisRateLimiter.Config config = RateLimitConfiguration.toConfig(10, 60);

        assertThat(config.getBurstCapacity() / config.getRequestedTokens()).isEqualTo(10);
        assertThat(config.getRequestedTokens() / config.getReplenishRate()).isEqualTo(6);
    }

    @Test
    @DisplayName("설정이 없으면 기본값: 로그인·가입 60초에 10번, 그 밖은 1초에 20번")
    void defaults() {
        runner.run(context -> {
            NovaGatewayRateLimitProperties properties = context.getBean(NovaGatewayRateLimitProperties.class);
            assertThat(properties.enabled()).isTrue();
            assertThat(properties.auth().paths()).containsExactly("/api/auth/v1/login", "/api/auth/v1/login/admin", "/api/auth/v1/login/admin/password", "/api/auth/v1/signup",
                    "/api/auth/v1/password/reset", "/api/auth/v1/password/reset/code",
                    "/api/auth/v1/signup/email/code", "/api/auth/v1/signup/email/verify");
            assertThat(properties.auth().requests()).isEqualTo(10);
            assertThat(properties.auth().seconds()).isEqualTo(60);
            assertThat(properties.api().requests()).isEqualTo(20);
            assertThat(properties.api().seconds()).isEqualTo(1);
        });
    }

    @Test
    @DisplayName("설정 파일 값으로 바꿀 수 있다")
    void overrides() {
        runner.withPropertyValues(
                "nova.gateway.rate-limit.auth.paths[0]=/api/auth/v1/otp",
                "nova.gateway.rate-limit.auth.requests=5",
                "nova.gateway.rate-limit.api.requests=100").run(context -> {
            NovaGatewayRateLimitProperties properties = context.getBean(NovaGatewayRateLimitProperties.class);
            assertThat(properties.auth().paths()).containsExactly("/api/auth/v1/otp");
            assertThat(properties.auth().requests()).isEqualTo(5);
            assertThat(properties.api().requests()).isEqualTo(100);
        });
    }

    @Test
    @DisplayName("0 이하 값이면 시작하지 않는다")
    void rejectsZero() {
        runner.withPropertyValues("nova.gateway.rate-limit.api.requests=0")
                .run(context -> assertThat(context).hasFailed());
    }
}
