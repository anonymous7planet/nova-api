package com.nova.anonymousplanet.discovery.configuration.properties;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.discovery.configuration.properties
 * fileName : DiscoveryUserPropertiesTest
 * author : Jinhong Min
 * date : 2026-12-23
 * description :
 * Eureka 접속 계정 설정 검증: 비어 있으면 시작 실패, 환경 변수 연결, 비밀번호 숨김
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-23      Jinhong Min      최초 생성
 * ==============================================
 */
class DiscoveryUserPropertiesTest {

    /** 실제 application.yml 을 읽는다 (설정 서버 없이) */
    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withInitializer(new ConfigDataApplicationContextInitializer())
            .withPropertyValues("spring.cloud.config.enabled=false")
            .withUserConfiguration(Config.class);

    @EnableConfigurationProperties(DiscoveryUserProperties.class)
    static class Config {
    }

    @ParameterizedTest(name = "[{0}]")
    @NullSource
    @ValueSource(strings = {"", " "})
    @DisplayName("비밀번호나 아이디가 비어 있으면 어떤 환경 변수를 넣을지 알려 주며 거부한다")
    void rejectsBlank(String blank) {
        assertThatThrownBy(() -> new DiscoveryUserProperties("admin", blank))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("DISCOVERY_ADMIN_PASSWORD");
        assertThatThrownBy(() -> new DiscoveryUserProperties(blank, "pw"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("DISCOVERY_ADMIN_NAME");
    }

    @Test
    @DisplayName("설정 서버가 없어도 환경 변수 값으로 계정을 만든다. 아이디 기본값은 admin")
    void readsEnvironmentVariables() {
        runner.withPropertyValues("DISCOVERY_ADMIN_PASSWORD=from-env").run(context -> {
            DiscoveryUserProperties properties = context.getBean(DiscoveryUserProperties.class);
            assertThat(properties.name()).isEqualTo("admin");
            assertThat(properties.password()).isEqualTo("from-env");
        });
    }

    @Test
    @DisplayName("비밀번호가 어디에도 없으면 서버가 시작하지 않는다")
    void failsWithoutPassword() {
        runner.withPropertyValues("DISCOVERY_ADMIN_PASSWORD=").run(context ->
                assertThat(context).hasFailed().getFailure().rootCause().hasMessageContaining("DISCOVERY_ADMIN_PASSWORD"));
    }

    @Test
    @DisplayName("서버 설정(기본값 없음)인데 환경 변수가 없으면, ${...} 글자를 비밀번호로 쓰지 않고 시작에 실패한다")
    void failsWhenPlaceholderIsNotResolved() {
        runner.withPropertyValues("nova.discovery.user.password=${NOT_REGISTERED_PASSWORD}").run(context ->
                assertThat(context).hasFailed().getFailure().rootCause().hasMessageContaining("DISCOVERY_ADMIN_PASSWORD"));
    }

    @Test
    @DisplayName("문자열로 찍어도 비밀번호는 가린다")
    void hidesPassword() {
        assertThat(new DiscoveryUserProperties("admin", "secret-pw").toString()).contains("admin").doesNotContain("secret-pw");
    }
}
