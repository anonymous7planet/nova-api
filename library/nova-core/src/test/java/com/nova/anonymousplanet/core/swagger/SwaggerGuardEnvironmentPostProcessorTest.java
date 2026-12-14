package com.nova.anonymousplanet.core.swagger;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.boot.SpringApplication;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Swagger 를 켜도 되는 환경인지 판단하고, 아니면 강제로 끄는지 확인
 */
class SwaggerGuardEnvironmentPostProcessorTest {

    private final SwaggerGuardEnvironmentPostProcessor processor = new SwaggerGuardEnvironmentPostProcessor();

    @ParameterizedTest(name = "프로필 [{0}], nova.swagger.enabled={1} → 켜짐 {2}")
    @CsvSource(delimiter = '|', value = {
            "local      | true  | true",
            "dev        | true  | true",
            "dev        | false | false",   // 설정에서 끔
            "prod       | true  | false",   // 운영은 설정과 관계없이 끔
            "staging    | true  | false",
            "prod,dev   | true  | false",   // 운영 프로필이 하나라도 있으면 끔
            "docker     | true  | false",   // 허용 목록(local·dev)에 없는 환경
            "''         | true  | false"    // 프로필 없음
    })
    @DisplayName("Swagger 는 local·dev 에서 nova.swagger.enabled=true 일 때만 켜진다")
    void decide(String profiles, boolean enabled, boolean expectedOn) {
        MockEnvironment environment = new MockEnvironment()
                .withProperty("nova.swagger.enabled", String.valueOf(enabled))
                // 설정 파일에서 springdoc 를 켜 두었더라도
                .withProperty("springdoc.api-docs.enabled", "true")
                .withProperty("springdoc.swagger-ui.enabled", "true");
        if (!profiles.isBlank()) {
            environment.setActiveProfiles(profiles.split(","));
        }

        processor.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getProperty("springdoc.api-docs.enabled", Boolean.class)).isEqualTo(expectedOn);
        assertThat(environment.getProperty("springdoc.swagger-ui.enabled", Boolean.class)).isEqualTo(expectedOn);
        assertThat(environment.getProperty("nova.swagger.enabled", Boolean.class)).isEqualTo(expectedOn);
    }
}
