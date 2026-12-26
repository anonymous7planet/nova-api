package com.nova.anonymousplanet.auth.member.socket;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.mock;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.socket
 * fileName : ChatSignalSubscriberTest
 * author : Jinhong Min
 * date : 2026-12-26
 * description : Redis 가 꺼져 있어도 서버는 켜져야 한다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-26      Jinhong Min      최초 생성
 * ==============================================
 */
class ChatSignalSubscriberTest {

    @Test
    @DisplayName("Redis 에 연결하지 못해도 오류를 내지 않고 다음에 다시 시도한다")
    void redisDown() throws Exception {
        LettuceConnectionFactory connectionFactory = new LettuceConnectionFactory("127.0.0.1", 1); // 꺼진 포트
        connectionFactory.afterPropertiesSet();
        connectionFactory.start();
        ChatSignalSubscriber subscriber = new ChatSignalSubscriber(connectionFactory, mock(ChatSignalBroker.class));

        assertThatCode(subscriber::ensureListening).doesNotThrowAnyException();
        assertThatCode(subscriber::ensureListening).doesNotThrowAnyException();

        subscriber.stop();
        connectionFactory.destroy();
    }
}
