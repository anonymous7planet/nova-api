package com.nova.anonymousplanet.web.configuration;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springdoc.core.properties.SwaggerUiConfigProperties;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.context.ApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 서비스 Swagger 기본값이 설정 값으로 들어가는지 확인 (코드로 넣으면 설정 새로고침 때 사라진다)
 */
class NovaSwaggerAutoConfigurationTest {

    private final WebApplicationContextRunner runner = new WebApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(NovaSwaggerAutoConfiguration.class))
            .withInitializer(context -> context.getEnvironment().setActiveProfiles("local"))
            .withPropertyValues(
                    "spring.application.name=nova-auth-service",
                    "nova.swagger.header-value=test-key");

    @Test
    @DisplayName("Swagger 를 켜면 예제 주소를 숨기고 호출 시간을 보여 준다")
    void appliesDefaults() {
        runner.withPropertyValues("nova.swagger.enabled=true").run(context -> {
            SwaggerUiConfigProperties properties = swaggerUi(context);
            assertThat(properties.isDisableSwaggerDefaultUrl()).isTrue();
            assertThat(properties.getDisplayRequestDuration()).isTrue();
        });
    }

    @Test
    @DisplayName("서비스 설정이 기본값보다 우선한다")
    void serviceValueWins() {
        runner.withPropertyValues("nova.swagger.enabled=true", "springdoc.swagger-ui.display-request-duration=false")
                .run(context -> assertThat(swaggerUi(context).getDisplayRequestDuration()).isFalse());
    }

    @Test
    @DisplayName("Swagger 를 끄면 아무것도 등록하지 않는다")
    void backsOffWhenDisabled() {
        runner.withPropertyValues("nova.swagger.enabled=false")
                .run(context -> assertThat(context).doesNotHaveBean(NovaSwaggerAutoConfiguration.class));
    }

    /** springdoc 이 설정 값에서 읽어 갈 화면 설정 */
    private static SwaggerUiConfigProperties swaggerUi(ApplicationContext context) {
        return Binder.get(context.getEnvironment())
                .bind("springdoc.swagger-ui", SwaggerUiConfigProperties.class)
                .get();
    }
}
