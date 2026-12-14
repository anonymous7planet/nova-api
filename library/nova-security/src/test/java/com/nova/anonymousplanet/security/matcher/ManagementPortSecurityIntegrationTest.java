package com.nova.anonymousplanet.security.matcher;

import com.nova.anonymousplanet.security.configuration.NovaSecurityConfigurer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalManagementPort;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.cloud.client.discovery.DiscoveryClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * 실제 서버(일반 포트 + 관리 포트)를 띄워 관리 포트 동작을 확인한다.
 * - 관리 포트: Prometheus 가 시크릿 없이 지표를 가져갈 수 있다
 * - 일반 포트: 지금처럼 게이트웨이 시크릿·출처 검사를 받는다
 */
@SpringBootTest(
        classes = ManagementPortSecurityIntegrationTest.TestApp.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "spring.application.name=test-service",
                "nova.security.x-gateway-secret=test-secret",
                "management.server.port=0",
                "management.endpoints.web.base-path=/nova/management",
                "management.endpoints.web.exposure.include=health,prometheus",
                "eureka.client.enabled=false",
                "spring.cloud.discovery.enabled=false"
        })
class ManagementPortSecurityIntegrationTest {

    @LocalServerPort
    int serverPort;

    @LocalManagementPort
    int managementPort;

    @Autowired
    ManagementPortRequestMatcher matcher;

    private final HttpClient client = HttpClient.newHttpClient();

    private HttpResponse<String> get(int port, String path) throws Exception {
        return client.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).GET().build(),
                HttpResponse.BodyHandlers.ofString());
    }

    @Test
    @DisplayName("관리 포트에서는 시크릿 없이 Prometheus 지표를 가져갈 수 있다")
    void prometheusOnManagementPort() throws Exception {
        HttpResponse<String> response = get(managementPort, "/nova/management/prometheus");

        assertThat(managementPort).isNotEqualTo(serverPort);
        assertThat(matcher.getManagementPort()).isEqualTo(managementPort);
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).contains("jvm_memory_used_bytes");
    }

    @Test
    @DisplayName("관리 포트에서도 헬스체크는 된다")
    void healthOnManagementPort() throws Exception {
        assertThat(get(managementPort, "/nova/management/health").statusCode()).isEqualTo(200);
    }

    @Test
    @DisplayName("일반 포트는 지금처럼 시크릿 없는 요청을 막는다 (관리 경로도 일반 포트에는 없다)")
    void servicePortStillProtected() throws Exception {
        assertThat(get(serverPort, "/v1/ping").statusCode()).isEqualTo(403);
        assertThat(get(serverPort, "/nova/management/prometheus").statusCode()).isNotEqualTo(200);
    }

    @Configuration(proxyBeanMethods = false)
    @EnableAutoConfiguration
    static class TestApp {

        @Bean
        DiscoveryClient discoveryClient() {
            return mock(DiscoveryClient.class);
        }

        @Bean
        SecurityFilterChain securityFilterChain(HttpSecurity http, NovaSecurityConfigurer configurer) throws Exception {
            return configurer.applyCommonConfig(http, new String[0]).build();
        }

        @Bean
        PingController pingController() {
            return new PingController();
        }
    }

    @RestController
    static class PingController {
        @GetMapping("/v1/ping")
        String ping() {
            return "pong";
        }
    }
}
