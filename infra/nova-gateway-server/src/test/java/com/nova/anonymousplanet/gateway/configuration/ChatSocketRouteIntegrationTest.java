package com.nova.anonymousplanet.gateway.configuration;

import com.nova.anonymousplanet.gateway.filter.CustomHeaderFilter;
import com.nova.anonymousplanet.gateway.filter.SlowLogFilter;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.http.HttpHeaders;
import io.netty.handler.codec.http.websocketx.PingWebSocketFrame;
import io.netty.handler.codec.http.websocketx.PongWebSocketFrame;
import io.netty.handler.codec.http.websocketx.TextWebSocketFrame;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.netty.DisposableServer;
import reactor.netty.http.server.HttpServer;
import reactor.netty.http.server.WebsocketServerSpec;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.net.http.WebSocketHandshakeException;
import java.time.Duration;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.gateway.configuration
 * fileName : ChatSocketRouteIntegrationTest
 * author : Jinhong Min
 * date : 2026-12-26
 * description : 채팅 신호 연결이 게이트웨이를 지나 유지되는지 (서킷 브레이커 시간 제한, 물음과 답, CORS, 끊는 값)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-26      Jinhong Min      최초 생성
 * ==============================================
 */
@SpringBootTest(
        classes = ChatSocketRouteIntegrationTest.TestApp.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "spring.application.name=test-gateway",
                "spring.cloud.config.enabled=false",
                "spring.cloud.bus.enabled=false",
                "eureka.client.enabled=false",
                "nova.security.x-gateway-secret=test-secret",
                "nova.security.client-header-value=test-app",
                "resilience4j.timelimiter.configs.default.timeout-duration=500ms"
        })
class ChatSocketRouteIntegrationTest {

    private static final BlockingQueue<String> SERVICE_EVENTS = new LinkedBlockingQueue<>();

    /** 연결되면 물음(ping)을 보내고, 1.5초 뒤(시간 제한의 3배) 신호를 보낸 다음 4001 로 끊는다 */
    private static final DisposableServer SERVICE = HttpServer.create().host("127.0.0.1").port(0)
            .handle((request, response) -> {
                HttpHeaders headers = request.requestHeaders();
                SERVICE_EVENTS.add(request.uri() + " " + headers.get("X-Gateway-Secret"));
                return response.sendWebsocket((in, out) -> {
                    in.receiveFrames().ofType(PongWebSocketFrame.class).subscribe(pong -> SERVICE_EVENTS.add("pong"));
                    return out.sendObject(Flux.concat(
                                    Mono.just(new PingWebSocketFrame(Unpooled.EMPTY_BUFFER)),
                                    Mono.delay(Duration.ofMillis(1500)).map(tick -> new TextWebSocketFrame("signal"))))
                            .then(Mono.defer(() -> out.sendClose(4001, "logged out")));
                }, WebsocketServerSpec.builder().handlePing(true).build());
            }).bindNow();

    @LocalServerPort
    int port;

    @DynamicPropertySource
    static void services(DynamicPropertyRegistry properties) {
        properties.add("spring.cloud.discovery.client.simple.instances.[NOVA-MEMBER-SERVICE][0].uri", () -> "http://127.0.0.1:" + SERVICE.port());
    }

    @AfterAll
    static void stopService() {
        SERVICE.disposeNow();
    }

    @BeforeEach
    void reset() {
        SERVICE_EVENTS.clear();
    }

    private WebSocket connect(String appHeader, WebSocket.Listener listener) {
        return HttpClient.newHttpClient().newWebSocketBuilder().header("X-Nova-Secret", appHeader)
                .header("Origin", "https://api.example.com") // 앱이 자동으로 붙이는 값. 로드밸런서 뒤에서는 게이트웨이 주소와 다르다
                .buildAsync(URI.create("ws://localhost:" + port + GatewayRouteConfiguration.CHAT_SOCKET_PATH), listener).join();
    }

    @Test
    @DisplayName("시간 제한이 지나도 연결이 유지되고, 신호와 끊는 값이 앱까지 오고, 앱의 답(pong)이 서비스까지 간다")
    void staysOpen() throws Exception {
        BlockingQueue<String> received = new LinkedBlockingQueue<>();
        connect("test-app", new WebSocket.Listener() {
            @Override
            public CompletionStage<?> onText(WebSocket socket, CharSequence data, boolean last) {
                received.add(data.toString());
                socket.request(1);
                return null;
            }

            @Override
            public CompletionStage<?> onClose(WebSocket socket, int statusCode, String reason) {
                received.add("close " + statusCode);
                return null;
            }

            @Override
            public void onError(WebSocket socket, Throwable error) {
                received.add("error " + error);
            }
        });

        assertThat(SERVICE_EVENTS.poll(5, TimeUnit.SECONDS)).isEqualTo("/v1/chat-socket test-secret");
        assertThat(SERVICE_EVENTS.poll(5, TimeUnit.SECONDS)).isEqualTo("pong");
        assertThat(received.poll(5, TimeUnit.SECONDS)).isEqualTo("signal");
        assertThat(received.poll(5, TimeUnit.SECONDS)).isEqualTo("close 4001");
    }

    @Test
    @DisplayName("앱 구분 값이 틀리면 연결 전에 403")
    void rejected() {
        Throwable error = catchThrowable(() -> connect("wrong", new WebSocket.Listener() { }));

        assertThat(error).isInstanceOf(CompletionException.class).cause().isInstanceOfSatisfying(WebSocketHandshakeException.class,
                e -> assertThat(e.getResponse().statusCode()).isEqualTo(403));
        assertThat(SERVICE_EVENTS).isEmpty();
    }

    @Configuration(proxyBeanMethods = false)
    @EnableAutoConfiguration
    @Import({GatewayRouteConfiguration.class, GatewayConfiguration.class, CircuitBreakerConfiguration.class, CorsCustomConfiguration.class,
            CustomHeaderFilter.class, SlowLogFilter.class})
    static class TestApp {

        @Bean
        SecurityWebFilterChain permitAll(ServerHttpSecurity http) {
            return http.csrf(ServerHttpSecurity.CsrfSpec::disable)
                    .authorizeExchange(exchange -> exchange.anyExchange().permitAll()).build();
        }
    }
}
