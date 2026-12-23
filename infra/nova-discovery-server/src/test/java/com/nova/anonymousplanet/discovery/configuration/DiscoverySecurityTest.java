package com.nova.anonymousplanet.discovery.configuration;

import com.nova.anonymousplanet.discovery.DiscoveryServerApplication;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.discovery.configuration
 * fileName : DiscoverySecurityTest
 * author : Jinhong Min
 * date : 2026-12-23
 * description :
 * discovery 서버를 실제로 띄워 설정한 계정만 접속되는지, 헬스체크만 로그인 없이 열리는지 검증
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-23      Jinhong Min      최초 생성
 * ==============================================
 */
@SpringBootTest(
        classes = DiscoveryServerApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "nova.discovery.user.name=eureka-user",
                "nova.discovery.user.password=test-only-pw",
                "management.endpoints.web.base-path=/nova/management",
                "management.endpoints.web.exposure.include=health,metrics",
                "management.health.defaults.enabled=false",
                "management.health.binders.enabled=false",
                "spring.cloud.config.enabled=false",
                "spring.cloud.bus.enabled=false",
                "eureka.client.register-with-eureka=false",
                "eureka.client.fetch-registry=false"
        })
class DiscoverySecurityTest {

    @Value("${local.server.port}")
    private int port;

    private final HttpClient client = HttpClient.newHttpClient();

    @Test
    @DisplayName("설정한 계정으로 Eureka 화면과 서비스 목록에 접속할 수 있다")
    void configuredAccount() throws Exception {
        assertThat(get("/", "eureka-user", "test-only-pw")).isEqualTo(200);
        assertThat(get("/eureka/apps", "eureka-user", "test-only-pw")).isEqualTo(200);
    }

    @Test
    @DisplayName("예전 고정 계정 admin/admin 은 거부한다")
    void oldFixedAccountIsRejected() throws Exception {
        assertThat(get("/", "admin", "admin")).isEqualTo(401);
        assertThat(get("/eureka/apps", "admin", "admin")).isEqualTo(401);
    }

    @Test
    @DisplayName("로그인 없이는 헬스체크만 되고 화면·서비스 목록·다른 관리 경로는 401")
    void onlyHealthIsPublic() throws Exception {
        assertThat(get("/nova/management/health", null, null)).isEqualTo(200);
        assertThat(get("/", null, null)).isEqualTo(401);
        assertThat(get("/eureka/apps", null, null)).isEqualTo(401);
        assertThat(get("/nova/management/metrics", null, null)).isEqualTo(401);
    }

    @Test
    @DisplayName("로그인 없이 가짜 서비스를 등록할 수 없다")
    void anonymousCannotRegister() throws Exception {
        HttpRequest request = HttpRequest.newBuilder(uri("/eureka/apps/NOVA-AUTH-SERVICE"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{}"))
                .build();

        assertThat(client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode()).isEqualTo(401);
    }

    private int get(String path, String name, String password) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(uri(path)).GET();
        if (name != null) {
            String credentials = name + ":" + password;
            request.header("Authorization", "Basic " + Base64.getEncoder().encodeToString(credentials.getBytes(StandardCharsets.UTF_8)));
        }
        return client.send(request.build(), HttpResponse.BodyHandlers.discarding()).statusCode();
    }

    private URI uri(String path) {
        return URI.create("http://localhost:" + port + path);
    }
}
