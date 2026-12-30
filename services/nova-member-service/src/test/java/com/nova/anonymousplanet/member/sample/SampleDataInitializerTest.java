package com.nova.anonymousplanet.member.sample;

import java.time.Duration;
import com.nova.anonymousplanet.core.exception.category.ServerException;
import com.nova.anonymousplanet.core.constant.error.CommonErrorCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.context.properties.source.ConfigurationPropertySources;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.SystemEnvironmentPropertySource;

import java.util.Map;

import static org.mockito.Mockito.times;
import static org.mockito.Mockito.doThrow;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.sample
 * fileName : SampleDataInitializerTest
 * author : Jinhong Min
 * date : 2026-12-26
 * description : 샘플 데이터는 개발자 PC 에서 환경 변수를 넣었을 때만 만들어지는지 확인
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-26      Jinhong Min      최초 생성
 * ==============================================
 */
class SampleDataInitializerTest {

    private static final String PASSWORD = "Test1234!@";

    @Configuration
    @Import(SampleDataInitializer.class)
    static class Config {
    }

    private static ApplicationContextRunner runner(String profiles, Map<String, Object> variables) {
        return new ApplicationContextRunner()
                .withAllowBeanDefinitionOverriding(true)
                .withInitializer(context -> {
                    context.getEnvironment().getPropertySources().addFirst(new SystemEnvironmentPropertySource("test-systemEnvironment", variables));
                    ConfigurationPropertySources.attach(context.getEnvironment());
                    if (!profiles.isEmpty()) {
                        context.getEnvironment().setActiveProfiles(profiles.split(","));
                    }
                })
                .withUserConfiguration(Config.class)
                .withBean("com.nova.anonymousplanet.member.sample.SampleDataCreator", SampleDataCreator.class, () -> mock(SampleDataCreator.class));
    }

    @ParameterizedTest
    @ValueSource(strings = {"local", "docker"})
    @DisplayName("local·docker 에서 환경 변수로 켜면 넣은 비밀번호로 만든다")
    void creates(String profile) {
        runner(profile, Map.of("NOVA_SAMPLEDATA_ENABLED", "true", "NOVA_SAMPLEDATA_PASSWORD", PASSWORD)).run(context -> {
            assertThat(context).hasNotFailed();
            context.getBean(SampleDataInitializer.class).run(null);
            verify(context.getBean(SampleDataCreator.class)).create(PASSWORD);
        });
    }

    @Test
    @DisplayName("켜지 않으면 등록되지 않는다")
    void offByDefault() {
        runner("prod", Map.of()).run(context -> assertThat(context).hasNotFailed().doesNotHaveBean(SampleDataInitializer.class));
        runner("local", Map.of("NOVA_SAMPLEDATA_ENABLED", "false")).run(context ->
                assertThat(context).hasNotFailed().doesNotHaveBean(SampleDataInitializer.class));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "dev", "staging", "prod", "local,prod", "docker,dev"})
    @DisplayName("서버 프로필이 하나라도 있거나 프로필이 없으면 시작하지 않는다")
    void failsOnServer(String profiles) {
        runner(profiles, Map.of("NOVA_SAMPLEDATA_ENABLED", "true", "NOVA_SAMPLEDATA_PASSWORD", PASSWORD)).run(context ->
                assertThat(context).getFailure().rootCause().hasMessageContaining("local, docker 프로필에서만"));
    }

    @Test
    @DisplayName("비밀번호가 없거나 가입 규칙에 맞지 않으면 시작하지 않고, 넣은 값은 오류에 나오지 않는다")
    void failsWithoutPassword() {
        runner("local", Map.of("NOVA_SAMPLEDATA_ENABLED", "true")).run(context ->
                assertThat(context).getFailure().rootCause().hasMessageContaining("NOVA_SAMPLEDATA_PASSWORD"));
        runner("local", Map.of("NOVA_SAMPLEDATA_ENABLED", "true", "NOVA_SAMPLEDATA_PASSWORD", "weakpass")).run(context ->
                assertThat(context).getFailure().rootCause().hasMessageContaining("NOVA_SAMPLEDATA_PASSWORD").hasMessageNotContaining("weakpass"));
        assertThat(new SampleDataProperties(true, PASSWORD).toString()).doesNotContain(PASSWORD);
    }

    @Test
    @DisplayName("auth 를 아직 못 부르면 다시 시도하고, 끝내 안 돼도 서버를 멈추지 않는다")
    void retries() {
        runner("local", Map.of("NOVA_SAMPLEDATA_ENABLED", "true", "NOVA_SAMPLEDATA_PASSWORD", PASSWORD)).run(context -> {
            SampleDataInitializer initializer = context.getBean(SampleDataInitializer.class);
            initializer.retryDelay = Duration.ZERO;
            SampleDataCreator creator = context.getBean(SampleDataCreator.class);
            doThrow(new ServerException(CommonErrorCode.BAD_GATEWAY)).when(creator).create(PASSWORD);

            assertThatCode(() -> initializer.run(null)).doesNotThrowAnyException();

            verify(creator, times(12)).create(PASSWORD);
        });
    }
}
