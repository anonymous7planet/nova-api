package com.nova.anonymousplanet.auth.member.configuration;

import com.nova.anonymousplanet.auth.member.socket.ChatSocketHandler;
import com.nova.anonymousplanet.auth.member.socket.ChatSocketHandshakeInterceptor;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.configuration
 * fileName : ChatSocketConfiguration
 * author : Jinhong Min
 * date : 2026-12-26
 * description : 채팅 신호 연결 주소
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-26      Jinhong Min      최초 생성
 * ==============================================
 */
@Configuration
@EnableWebSocket
@RequiredArgsConstructor
public class ChatSocketConfiguration implements WebSocketConfigurer {

    /** 게이트웨이 주소는 /api/auth/v1/chat-socket. 게이트웨이의 GatewayRouteConfiguration.CHAT_SOCKET_PATH 와 짝이다 */
    public static final String PATH = "/v1/chat-socket";

    private final ChatSocketHandler chatSocketHandler;

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(chatSocketHandler, PATH).addInterceptors(new ChatSocketHandshakeInterceptor());
    }
}
