package com.nova.anonymousplanet.auth.member.socket;

import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.socket
 * fileName : ChatSignalSubscriber
 * author : Jinhong Min
 * date : 2026-12-26
 * description : 다른 auth 서버가 올린 채팅 신호를 받도록 Redis 를 구독한다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-26      Jinhong Min      최초 생성
 * ==============================================
 */
@Slf4j
@Component
public class ChatSignalSubscriber {

    private final RedisMessageListenerContainer container = new RedisMessageListenerContainer();

    public ChatSignalSubscriber(RedisConnectionFactory connectionFactory, ChatSignalBroker chatSignalBroker) {
        container.setConnectionFactory(connectionFactory);
        container.addMessageListener(chatSignalBroker, new ChannelTopic(ChatSignalBroker.CHANNEL));
        container.afterPropertiesSet();
    }

    /** 구독이 끊겨 있으면 다시 한다. 빈으로 등록해 자동으로 시작하면 Redis 가 꺼져 있을 때 서버가 켜지지 않으므로 직접 시작한다 */
    @Scheduled(fixedDelay = 10_000)
    public void ensureListening() {
        if (container.isListening()) {
            return;
        }
        try {
            container.stop();
            container.start();
            log.info("채팅 신호 구독 시작");
        } catch (RuntimeException e) {
            log.warn("채팅 신호 구독 실패. 10초 뒤 다시 시도합니다. cause={}", e.toString());
        }
    }

    @PreDestroy
    void stop() throws Exception {
        container.destroy();
    }
}
