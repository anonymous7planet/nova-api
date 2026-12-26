package com.nova.anonymousplanet.auth.member.socket;

import com.nova.anonymousplanet.auth.dto.v1.RefreshTokenStoreDto;
import com.nova.anonymousplanet.auth.service.jwt.JwtRefreshTokenStore;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.PingMessage;
import org.springframework.web.socket.PongMessage;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.socket
 * fileName : ChatSocketHandler
 * author : Jinhong Min
 * date : 2026-12-26
 * description : 이 서버에 연결된 앱들. 신호를 보내고, 로그아웃했거나 응답이 없는 연결을 끊는다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-26      Jinhong Min      최초 생성
 * ==============================================
 */
@Slf4j
@Component
public class ChatSocketHandler extends TextWebSocketHandler {

    /** 로그인 세션이 사라진 연결을 끊을 때의 값. 앱은 이 값을 받으면 다시 연결하지 않고 로그인 상태를 확인한다 */
    public static final CloseStatus LOGGED_OUT = new CloseStatus(4001, "logged out");
    /** 같은 기기가 새로 연결해 예전 연결을 끊을 때의 값 */
    public static final CloseStatus REPLACED = new CloseStatus(4002, "replaced");

    private static final int SEND_TIME_LIMIT_MS = 5_000;
    private static final int BUFFER_LIMIT_BYTES = 16 * 1024;
    /** 앱은 아무것도 보내지 않는다. 큰 글을 보내면 연결이 끊긴다 */
    private static final int RECEIVE_LIMIT_BYTES = 1024;

    private final JwtRefreshTokenStore tokenStore;
    private final JsonMapper jsonMapper;
    private final Executor executor;

    /** 회원 ID → 기기 ID → 연결 */
    private final Map<Long, Map<String, Connection>> connections = new ConcurrentHashMap<>();

    @Autowired
    public ChatSocketHandler(JwtRefreshTokenStore tokenStore, JsonMapper jsonMapper) {
        this(tokenStore, jsonMapper, Thread::startVirtualThread); // 느린 연결 하나가 다른 연결을 막지 않게 따로 보낸다
    }

    ChatSocketHandler(JwtRefreshTokenStore tokenStore, JsonMapper jsonMapper, Executor executor) {
        this.tokenStore = tokenStore;
        this.jsonMapper = jsonMapper;
        this.executor = executor;
    }

    /** 앱에 보내는 내용 */
    private record Payload(String type, Long roomId) {
    }

    private static final class Connection {

        private final Long userId;
        private final String userUuid;
        private final String deviceId;
        private final WebSocketSession session;
        private volatile boolean alive = true;

        private Connection(WebSocketSession session) {
            this.userId = (Long) session.getAttributes().get(ChatSocketHandshakeInterceptor.USER_ID);
            this.userUuid = (String) session.getAttributes().get(ChatSocketHandshakeInterceptor.USER_UUID);
            this.deviceId = (String) session.getAttributes().get(ChatSocketHandshakeInterceptor.DEVICE_ID);
            this.session = new ConcurrentWebSocketSessionDecorator(session, SEND_TIME_LIMIT_MS, BUFFER_LIMIT_BYTES);
        }
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        session.setTextMessageSizeLimit(RECEIVE_LIMIT_BYTES);
        session.setBinaryMessageSizeLimit(RECEIVE_LIMIT_BYTES);
        Connection connection = new Connection(session);
        Connection[] old = new Connection[1];
        connections.compute(connection.userId, (userId, devices) -> {
            Map<String, Connection> updated = devices == null ? new ConcurrentHashMap<>() : devices;
            old[0] = updated.put(connection.deviceId, connection);
            return updated;
        });
        if (old[0] != null) {
            close(old[0], REPLACED);
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        Long userId = (Long) session.getAttributes().get(ChatSocketHandshakeInterceptor.USER_ID);
        connections.computeIfPresent(userId, (id, devices) -> {
            devices.values().removeIf(connection -> connection.session.getId().equals(session.getId())); // 새로 연결된 것은 남긴다
            return devices.isEmpty() ? null : devices;
        });
    }

    @Override
    protected void handlePongMessage(WebSocketSession session, PongMessage message) {
        Map<String, Connection> devices = connections.getOrDefault((Long) session.getAttributes().get(ChatSocketHandshakeInterceptor.USER_ID), Map.of());
        devices.values().stream().filter(connection -> connection.session.getId().equals(session.getId())).forEach(connection -> connection.alive = true);
    }

    /** 연결이 끊기는 흔한 일이다 (앱을 닫음, 지하철). 끊긴 뒤에는 afterConnectionClosed 가 정리한다 */
    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) {
        log.debug("채팅 신호 연결 오류 sessionId={}, cause={}", session.getId(), exception.toString());
    }

    /** 이 서버에 연결된 회원에게만 보낸다. 연결되지 않은 회원은 앱을 열 때 API 로 확인한다 */
    public void deliver(ChatSignal signal) {
        TextMessage message = new TextMessage(jsonMapper.writeValueAsString(new Payload(signal.type().getCode(), signal.roomId())));
        for (Long userId : signal.userIds()) {
            connections.getOrDefault(userId, Map.of()).values().forEach(connection -> executor.execute(() -> send(connection, message)));
        }
    }

    /** 30초마다: 로그아웃·정지·탈퇴로 로그인 세션이 사라졌거나, 지난번 물음(ping)에 답이 없는 연결을 끊는다 */
    @Scheduled(fixedDelay = 30_000, initialDelay = 30_000)
    public void checkConnections() {
        connections.values().forEach(devices -> devices.values().forEach(connection -> executor.execute(() -> check(connection))));
    }

    private void check(Connection connection) {
        if (!connection.alive) {
            close(connection, CloseStatus.SESSION_NOT_RELIABLE);
            return;
        }
        if (!isLoggedIn(connection)) {
            close(connection, LOGGED_OUT);
            return;
        }
        connection.alive = false;
        send(connection, new PingMessage());
    }

    private boolean isLoggedIn(Connection connection) {
        try {
            return tokenStore.get(new RefreshTokenStoreDto.GetRequest(connection.userUuid, connection.deviceId)).isPresent();
        } catch (RuntimeException e) {
            log.warn("채팅 신호 연결의 로그인 확인 실패. 다음에 다시 확인합니다. userUuid={}", connection.userUuid, e);
            return true;
        }
    }

    private void send(Connection connection, WebSocketMessage<?> message) {
        try {
            connection.session.sendMessage(message);
        } catch (IOException | RuntimeException e) { // 그사이 끊겼거나 너무 느린 연결
            log.debug("채팅 신호 보내기 실패 userUuid={}, cause={}", connection.userUuid, e.toString());
            close(connection, CloseStatus.SESSION_NOT_RELIABLE);
        }
    }

    private void close(Connection connection, CloseStatus status) {
        try {
            connection.session.close(status);
        } catch (IOException | RuntimeException e) {
            log.debug("채팅 신호 연결 끊기 실패 userUuid={}, cause={}", connection.userUuid, e.toString());
        }
    }
}
