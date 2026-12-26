package com.nova.anonymousplanet.auth.member.socket;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.connection.Message;
import org.springframework.data.redis.connection.MessageListener;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.socket
 * fileName : ChatSignalBroker
 * author : Jinhong Min
 * date : 2026-12-26
 * description : 채팅 신호를 Redis 로 모든 auth 서버에 전달한다. 상대가 다른 서버에 연결돼 있을 수 있기 때문이다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-26      Jinhong Min      최초 생성
 * ==============================================
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ChatSignalBroker implements MessageListener {

    public static final String CHANNEL = "nova:chat:signal";

    private final StringRedisTemplate redisTemplate;
    private final ChatSocketHandler socketHandler;
    private final JsonMapper jsonMapper;

    /** 저장이 끝난 뒤에만 알린다. 대화는 이미 저장됐으므로 신호를 보내지 못해도 보내기는 성공이다 */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void publish(ChatSignal signal) {
        try {
            redisTemplate.convertAndSend(CHANNEL, jsonMapper.writeValueAsString(signal));
        } catch (RuntimeException e) {
            log.warn("채팅 신호 전달 실패 roomId={}, type={}", signal.roomId(), signal.type(), e);
        }
    }

    @Override
    public void onMessage(Message message, byte[] pattern) {
        try {
            socketHandler.deliver(jsonMapper.readValue(new String(message.getBody(), StandardCharsets.UTF_8), ChatSignal.class));
        } catch (RuntimeException e) {
            log.warn("채팅 신호 처리 실패", e);
        }
    }
}
