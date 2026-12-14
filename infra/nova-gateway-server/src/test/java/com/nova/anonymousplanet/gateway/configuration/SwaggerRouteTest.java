package com.nova.anonymousplanet.gateway.configuration;

import ch.qos.logback.classic.LoggerContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.WebApplicationType;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.logging.LoggingSystem;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.cloud.gateway.route.Route;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Swagger 문서 라우트가 허용 환경에서만, API 문서 경로에만 생기는지 확인 (실제 게이트웨이 컨텍스트)
 */
class SwaggerRouteTest {

    /** prod 프로필 로그 설정이 운영 경로(/var/log/nova)에 파일을 만들지 않도록 임시 폴더로 돌린다 */
    @TempDir
    Path logDir;

    /** 로그 파일을 닫아야 임시 폴더를 지울 수 있고, 다음 테스트도 깨끗한 로그 설정으로 시작한다 */
    @AfterEach
    void resetLogging() {
        LoggingSystem.get(getClass().getClassLoader()).cleanUp();
        ((LoggerContext) LoggerFactory.getILoggerFactory()).reset();
    }

    private ConfigurableApplicationContext start(String profile) {
        return new SpringApplicationBuilder(TestApp.class)
                .web(WebApplicationType.REACTIVE)
                .profiles(profile)
                .properties(
                        "server.port=0",
                        "nova.logging.base-dir=" + logDir.toString().replace('\\', '/'),
                        "spring.application.name=nova-gateway-test",
                        "spring.cloud.config.enabled=false",
                        "spring.cloud.bus.enabled=false",       // Kafka 연결 시도(로그 폭주) 방지
                        "eureka.client.enabled=false",
                        "spring.cloud.discovery.enabled=false",
                        "nova.security.x-gateway-secret=test-secret",
                        "nova.swagger.enabled=true",           // 설정에서 켜 두어도 운영에서는 꺼져야 한다
                        "nova.swagger.header-value=test-swagger-key")
                .run();
    }

    private List<Route> routes(ConfigurableApplicationContext context) {
        return context.getBean(RouteLocator.class).getRoutes().collectList().block();
    }

    private static boolean matches(Route route, String path) {
        MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get(path));
        return Boolean.TRUE.equals(Mono.from(route.getPredicate().apply(exchange)).block());
    }

    @Test
    @DisplayName("운영(prod)에서는 nova.swagger.enabled=true 여도 Swagger 라우트가 없고 springdoc 도 꺼진다")
    void noSwaggerRoutesInProd() {
        try (ConfigurableApplicationContext context = start("prod")) {
            assertThat(routes(context)).extracting(Route::getId)
                    .containsExactlyInAnyOrder("system-service", "notification-service", "auth-service", "user-service");
            ConfigurableEnvironment environment = context.getEnvironment();
            assertThat(environment.getProperty("springdoc.api-docs.enabled")).isEqualTo("false");
            assertThat(environment.getProperty("springdoc.swagger-ui.enabled")).isEqualTo("false");
        }
    }

    @Test
    @DisplayName("dev 에서는 Swagger 라우트가 생기지만 API 문서 경로만 받는다 (일반 API 우회 통로 아님)")
    void swaggerRoutesOnlyForApiDocsInDev() {
        try (ConfigurableApplicationContext context = start("dev")) {
            Route authDocs = routes(context).stream().filter(r -> r.getId().equals("auth-api-docs")).findFirst().orElseThrow();

            assertThat(matches(authDocs, "/nova-auth-service/v3/api-docs")).isTrue();
            assertThat(matches(authDocs, "/nova-auth-service/v3/api-docs/swagger-config")).isTrue();
            assertThat(matches(authDocs, "/nova-auth-service/v1/login")).isFalse();
            assertThat(matches(authDocs, "/nova-auth-service/v1/admin/sessions")).isFalse();
        }
    }

    @Test
    @DisplayName("user-service: /api/user/** 는 user-service 로, 문서 라우트는 dev 에서만 API 문서 경로를 받는다")
    void userServiceRoutes() {
        try (ConfigurableApplicationContext context = start("dev")) {
            List<Route> routes = routes(context);
            Route user = routes.stream().filter(r -> r.getId().equals("user-service")).findFirst().orElseThrow();
            Route userDocs = routes.stream().filter(r -> r.getId().equals("user-api-docs")).findFirst().orElseThrow();

            assertThat(user.getUri().toString()).isEqualTo("lb://NOVA-USER-SERVICE");
            assertThat(matches(user, "/api/user/v1/profile")).isTrue();
            assertThat(matches(user, "/api/auth/v1/login")).isFalse();
            assertThat(matches(userDocs, "/nova-user-service/v3/api-docs")).isTrue();
            assertThat(matches(userDocs, "/nova-user-service/v1/profile")).isFalse();
        }
    }

    @Configuration(proxyBeanMethods = false)
    @EnableAutoConfiguration
    @Import(GatewayRouteConfiguration.class)
    static class TestApp {
    }
}
