package com.nova.anonymousplanet.client.configuration;

import com.nova.anonymousplanet.client.retry.IdempotentOnlyRetryer;
import feign.Logger;
import feign.Request;
import feign.Retryer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.client.configuration
 * fileName : FeignDefaultConfigurationTest
 * author : Jinhong Min
 * date : 2026-12-10
 * description :
 * Feign 공통 설정의 기본값과 nova.client.* 설정 반영 검증
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-10      Jinhong Min      최초 생성
 * ==============================================
 */
class FeignDefaultConfigurationTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(FeignDefaultConfiguration.class);

    @Test
    @DisplayName("설정이 없으면 기본값을 사용한다: 연결 5초, 응답 10초, 로그 BASIC, 조회 요청만 재시도")
    void defaults() {
        runner.run(context -> {
            Request.Options options = context.getBean(Request.Options.class);
            assertThat(options.connectTimeout()).isEqualTo(5_000);
            assertThat(options.connectTimeoutUnit()).isEqualTo(TimeUnit.MILLISECONDS);
            assertThat(options.readTimeout()).isEqualTo(10_000);
            assertThat(options.readTimeoutUnit()).isEqualTo(TimeUnit.MILLISECONDS);

            assertThat(context.getBean(Logger.Level.class)).isEqualTo(Logger.Level.BASIC);
            assertThat(context.getBean(Retryer.class)).isInstanceOf(IdempotentOnlyRetryer.class);
        });
    }

    @Test
    @DisplayName("nova.client.* 설정 값으로 타임아웃과 로그 레벨을 바꿀 수 있다")
    void customValues() {
        runner.withPropertyValues(
                        "nova.client.connect-timeout=2s",
                        "nova.client.read-timeout=1500ms",
                        "nova.client.logger-level=full")
                .run(context -> {
                    Request.Options options = context.getBean(Request.Options.class);
                    assertThat(options.connectTimeout()).isEqualTo(2_000);
                    assertThat(options.readTimeout()).isEqualTo(1_500);
                    assertThat(context.getBean(Logger.Level.class)).isEqualTo(Logger.Level.FULL);
                });
    }

    @Test
    @DisplayName("재시도를 끄거나 총 시도 횟수가 1 이하이면 재시도하지 않는다")
    void retryDisabled() {
        runner.withPropertyValues("nova.client.retry.enabled=false")
                .run(context -> assertThat(context.getBean(Retryer.class)).isSameAs(Retryer.NEVER_RETRY));

        runner.withPropertyValues("nova.client.retry.max-attempts=1")
                .run(context -> assertThat(context.getBean(Retryer.class)).isSameAs(Retryer.NEVER_RETRY));
    }

    @Test
    @DisplayName("서비스가 직접 등록한 Retryer가 있으면 그것을 사용한다")
    void customRetryerWins() {
        runner.withBean("customRetryer", Retryer.class, () -> Retryer.NEVER_RETRY)
                .run(context -> {
                    assertThat(context.getBeansOfType(Retryer.class)).hasSize(1);
                    assertThat(context.getBean(Retryer.class)).isSameAs(Retryer.NEVER_RETRY);
                });
    }
}
