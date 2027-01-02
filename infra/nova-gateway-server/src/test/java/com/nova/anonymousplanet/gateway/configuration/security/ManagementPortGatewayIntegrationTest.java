package com.nova.anonymousplanet.gateway.configuration.security;

import com.nova.anonymousplanet.gateway.configuration.properties.NovaGatewaySecurityProperties;
import com.nova.anonymousplanet.gateway.service.jwt.JwtRefreshTokenStore;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalManagementPort;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import reactor.core.publisher.Mono;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * 실제 서버(일반 포트 + 관리 포트)를 띄워 게이트웨이 관리 포트 동작을 확인한다.
 * - 관리 포트: Prometheus 가 토큰 없이 지표를 가져갈 수 있다
 * - 일반 포트: 관리 경로는 지금처럼 토큰(ADMIN)이 필요하다
 */
@SpringBootTest(
        classes = ManagementPortGatewayIntegrationTest.TestApp.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "spring.application.name=test-gateway",
                "spring.cloud.bus.enabled=false",      // Kafka 가 없어 연결을 시도하지 않게
                "spring.cloud.config.enabled=false",
                "eureka.client.enabled=false",
                "spring.cloud.discovery.enabled=false",
                "management.server.port=0",
                "management.endpoints.web.base-path=/nova/management",
                "management.endpoints.web.exposure.include=health,prometheus"
        })
class ManagementPortGatewayIntegrationTest {

    @LocalServerPort
    int serverPort;

    @LocalManagementPort
    int managementPort;

    @Autowired
    ManagementPortExchangeMatcher matcher;

    private final HttpClient client = HttpClient.newHttpClient();

    private HttpResponse<String> get(int port, String path) throws Exception {
        return client.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).GET().build(),
                HttpResponse.BodyHandlers.ofString());
    }

    @Test
    @DisplayName("관리 포트에서는 토큰 없이 Prometheus 지표를 가져갈 수 있다")
    void prometheusOnManagementPort() throws Exception {
        HttpResponse<String> response = get(managementPort, "/nova/management/prometheus");

        assertThat(managementPort).isNotEqualTo(serverPort);
        assertThat(matcher.getManagementPort()).isEqualTo(managementPort);
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).contains("jvm_memory_used_bytes");
    }

    @Test
    @DisplayName("일반 포트의 관리 경로는 토큰 없으면 401 (관리 포트를 열어도 정문은 그대로 잠겨 있다)")
    void servicePortManagementStillProtected() throws Exception {
        assertThat(get(serverPort, "/nova/management/prometheus").statusCode()).isEqualTo(401);
    }

    @Configuration(proxyBeanMethods = false)
    @EnableAutoConfiguration
    @Import({SecurityConfiguration.class, ManagementPortExchangeMatcher.class})
    static class TestApp {

        @Bean
        ReactiveJwtDecoder reactiveJwtDecoder() {
            return token -> Mono.error(new BadJwtException("이 테스트는 토큰을 쓰지 않는다"));
        }

        @Bean
        JwtSessionAuthenticationConverter jwtSessionAuthenticationConverter() {
            return new JwtSessionAuthenticationConverter(mock(JwtRefreshTokenStore.class));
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
