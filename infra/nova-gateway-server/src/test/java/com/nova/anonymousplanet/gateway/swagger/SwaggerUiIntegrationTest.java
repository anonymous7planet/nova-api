package com.nova.anonymousplanet.gateway.swagger;

import com.nova.anonymousplanet.gateway.configuration.properties.NovaGatewaySecurityProperties;
import com.nova.anonymousplanet.gateway.configuration.security.GatewayAuthenticationEntryPoint;
import com.nova.anonymousplanet.gateway.configuration.security.JwtSessionAuthenticationConverter;
import com.nova.anonymousplanet.gateway.configuration.security.ManagementPortExchangeMatcher;
import com.nova.anonymousplanet.gateway.configuration.security.SecurityConfiguration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.cloud.context.environment.EnvironmentChangeEvent;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.test.context.ActiveProfiles;
import reactor.core.publisher.Mono;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * 통합 Swagger 화면이 로그인 없이 열리고, 서비스 목록을 보여 주는지 확인 (진짜 게이트웨이 보안 설정 사용)
 */
@SpringBootTest(
        classes = SwaggerUiIntegrationTest.TestApp.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "spring.application.name=test-gateway",
                "spring.cloud.config.enabled=false",
                "spring.cloud.bus.enabled=false",
                "eureka.client.enabled=false",
                // Eureka 대신 쓰는 서비스 목록
                "spring.cloud.discovery.client.simple.instances.nova-auth-service[0].uri=http://localhost:1",
                "spring.cloud.discovery.client.simple.instances.nova-gateway-server[0].uri=http://localhost:1",
                "nova.swagger.enabled=true"
        })
@ActiveProfiles("local") // dev 는 로그를 /var/log/nova 에 써서 권한 없는 곳(CI)에서 시작하지 못한다
class SwaggerUiIntegrationTest {

    @LocalServerPort
    int port;

    @Autowired
    ApplicationContext context;

    private HttpResponse<String> get(String path) throws Exception {
        try (HttpClient client = HttpClient.newHttpClient()) {
            return client.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).GET().build(),
                    HttpResponse.BodyHandlers.ofString());
        }
    }

    @Test
    @DisplayName("/swagger-ui.html 은 로그인 없이 열리고 Swagger 화면으로 이동한다")
    void opensWithoutLogin() throws Exception {
        HttpResponse<String> first = get("/swagger-ui.html");

        assertThat(first.statusCode()).isEqualTo(302);
        String location = first.headers().firstValue("Location").orElseThrow();
        assertThat(location).isEqualTo("/swagger-ui/index.html");
        assertThat(get(location).statusCode()).isEqualTo(200);
    }

    @Test
    @DisplayName("화면은 서비스 목록(/swagger-dynamic)을 읽고, 목록에는 API 서비스만 나온다")
    void showsServices() throws Exception {
        assertThat(initializer()).contains("\"configUrl\" : \"/swagger-dynamic\"").doesNotContain("petstore");

        assertThat(get("/swagger-dynamic").body())
                .contains("/nova-auth-service/v3/api-docs")
                .doesNotContain("nova-gateway-server");
    }

    @Test
    @DisplayName("설정 새로고침(Bus refresh)이 와도 서비스 목록 주소가 초기화되지 않는다")
    void keepsConfigUrlAfterRefresh() throws Exception {
        context.publishEvent(new EnvironmentChangeEvent(context, Set.of("any.key")));

        assertThat(initializer()).contains("\"configUrl\" : \"/swagger-dynamic\"").doesNotContain("petstore");
    }

    private String initializer() throws Exception {
        return get("/swagger-ui/swagger-initializer.js").body();
    }

    @Configuration(proxyBeanMethods = false)
    @EnableAutoConfiguration
    @Import({SecurityConfiguration.class, ManagementPortExchangeMatcher.class,
            SwaggerConfigController.class, SwaggerServiceResolver.class})
    static class TestApp {

        @Bean
        ReactiveJwtDecoder reactiveJwtDecoder() {
            return token -> Mono.error(new BadJwtException("이 테스트는 토큰을 쓰지 않는다"));
        }

        @Bean
        JwtSessionAuthenticationConverter jwtSessionAuthenticationConverter() {
            return mock(JwtSessionAuthenticationConverter.class);
        }

        @Bean
        GatewayAuthenticationEntryPoint gatewayAuthenticationEntryPoint() {
            return new GatewayAuthenticationEntryPoint();
        }

        @Bean
        NovaGatewaySecurityProperties novaGatewaySecurityProperties() {
            return new NovaGatewaySecurityProperties(List.of());
        }
    }
}
