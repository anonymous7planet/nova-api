package com.nova.anonymousplanet.auth.member.socket;

import com.nova.anonymousplanet.auth.dto.v1.RefreshTokenStoreDto;
import com.nova.anonymousplanet.auth.member.constant.ChatSignalTypeCode;
import com.nova.anonymousplanet.auth.service.jwt.JwtRefreshTokenStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.PingMessage;
import org.springframework.web.socket.PongMessage;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.socket
 * fileName : ChatSocketHandlerTest
 * author : Jinhong Min
 * date : 2026-12-26
 * description : 채팅 신호 연결: 받을 기기, 같은 기기의 재연결, 로그아웃과 응답 없음 확인
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-26      Jinhong Min      최초 생성
 * ==============================================
 */
class ChatSocketHandlerTest {

    private static final TextMessage SIGNAL = new TextMessage("{\"type\":\"NEW_MESSAGE\",\"roomId\":12}");

    private final JwtRefreshTokenStore tokenStore = mock(JwtRefreshTokenStore.class);
    private final ChatSocketHandler handler = new ChatSocketHandler(tokenStore, JsonMapper.builder().build(), Runnable::run);

    @BeforeEach
    void loggedIn() {
        when(tokenStore.get(any())).thenReturn(Optional.of(mock(RefreshTokenStoreDto.GetResponse.class)));
    }

    private WebSocketSession connect(long userId, String deviceId, String sessionId) {
        WebSocketSession session = mock(WebSocketSession.class);
        when(session.getId()).thenReturn(sessionId);
        when(session.isOpen()).thenReturn(true);
        when(session.getAttributes()).thenReturn(Map.of("userId", userId, "userUuid", "uuid-" + userId, "deviceId", deviceId));
        handler.afterConnectionEstablished(session);
        return session;
    }

    private void deliver(Long... userIds) {
        handler.deliver(new ChatSignal(ChatSignalTypeCode.NEW_MESSAGE, 12L, List.of(userIds)));
    }

    @Test
    @DisplayName("받을 회원의 모든 기기에만 보내고, 받을 회원 번호는 넣지 않는다")
    void deliversToAllDevices() throws IOException {
        WebSocketSession phone = connect(1, "phone", "a");
        WebSocketSession tablet = connect(1, "tablet", "b");
        WebSocketSession stranger = connect(3, "phone", "c");

        deliver(1L, 2L);

        verify(phone).sendMessage(SIGNAL);
        verify(tablet).sendMessage(SIGNAL);
        verify(stranger, never()).sendMessage(any());
    }

    @Test
    @DisplayName("같은 기기가 다시 연결하면 예전 연결을 끊고, 늦게 온 예전 연결의 종료가 새 연결을 지우지 않는다")
    void reconnect() throws IOException {
        WebSocketSession old = connect(1, "phone", "a");
        WebSocketSession renewed = connect(1, "phone", "b");
        verify(old).close(ChatSocketHandler.REPLACED);
        handler.afterConnectionClosed(old, ChatSocketHandler.REPLACED);

        deliver(1L);

        verify(old, never()).sendMessage(any());
        verify(renewed).sendMessage(SIGNAL);
    }

    @Test
    @DisplayName("끊긴 연결에는 보내지 않는다")
    void closed() throws IOException {
        WebSocketSession session = connect(1, "phone", "a");
        handler.afterConnectionClosed(session, CloseStatus.NORMAL);

        deliver(1L);

        verify(session, never()).sendMessage(any());
    }

    @Test
    @DisplayName("한 기기에 보내지 못하면 그 연결만 끊고 다른 기기에는 보낸다")
    void sendFailure() throws IOException {
        WebSocketSession broken = connect(1, "phone", "a");
        WebSocketSession tablet = connect(1, "tablet", "b");
        doThrow(new IOException("끊김")).when(broken).sendMessage(any());

        deliver(1L);

        verify(broken).close(CloseStatus.SESSION_NOT_RELIABLE);
        verify(tablet).sendMessage(SIGNAL);
    }

    @Test
    @DisplayName("로그인 세션이 사라진 기기는 4001 로 끊고, 남은 기기에는 물음(ping)을 보낸다")
    void loggedOut() throws IOException {
        WebSocketSession phone = connect(1, "phone", "a");
        WebSocketSession tablet = connect(1, "tablet", "b");
        when(tokenStore.get(new RefreshTokenStoreDto.GetRequest("uuid-1", "phone"))).thenReturn(Optional.empty());

        handler.checkConnections();

        verify(phone).close(ChatSocketHandler.LOGGED_OUT);
        verify(tablet).sendMessage(any(PingMessage.class));
        verify(tablet, never()).close(any());
    }

    @Test
    @DisplayName("답(pong)이 오면 유지하고, 다음 확인까지 답이 없으면 끊는다")
    void noPong() throws Exception {
        WebSocketSession session = connect(1, "phone", "a");
        handler.checkConnections();
        handler.handleMessage(session, new PongMessage());
        handler.checkConnections();
        verify(session, times(2)).sendMessage(any(PingMessage.class));
        verify(session, never()).close(any());

        handler.checkConnections();

        verify(session).close(CloseStatus.SESSION_NOT_RELIABLE);
    }

    @Test
    @DisplayName("Redis 가 잠깐 멈춰 로그인을 확인하지 못하면 끊지 않는다")
    void redisDown() throws IOException {
        WebSocketSession session = connect(1, "phone", "a");
        when(tokenStore.get(any())).thenThrow(new IllegalStateException("Redis 연결 실패"));

        handler.checkConnections();

        verify(session, never()).close(any());
    }
}
