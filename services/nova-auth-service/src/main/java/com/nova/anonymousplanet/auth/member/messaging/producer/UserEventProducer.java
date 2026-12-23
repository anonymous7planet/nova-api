package com.nova.anonymousplanet.auth.member.messaging.producer;

import com.nova.anonymousplanet.sample.topic.UserTopic;
import com.nova.anonymousplanet.messaging.event.NovaEvent;
import com.nova.anonymousplanet.messaging.producer.outbox.OutboxEventPublisher;
import com.nova.anonymousplanet.sample.event.UserEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.messaging.producer
 * fileName : UserEventProducer
 * author : Jinhong Min
 * date : 2026-03-18
 * description :
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-03-18      Jinhong Min      최초 생성
 * 2026-12-23      Jinhong Min      Kafka로 바로 보내지 않고 Outbox에 저장
 * ==============================================
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class UserEventProducer {

    private final OutboxEventPublisher outboxEventPublisher;

    /**
     * 회원가입 이벤트 발행
     * - 가입과 같은 트랜잭션에서 Outbox(tb_outbox_event)에 저장한다. 가입이 취소되면 이벤트도 함께 취소된다.
     * - 실제 전송은 OutboxRelay가 1초마다 한다. Kafka가 꺼져 있어도 가입은 성공하고, 이벤트는 보내질 때까지 남는다.
     * - 트랜잭션 밖에서 부르면 조용히 넘어가지 않고 오류가 나도록 @TransactionalEventListener 대신 @EventListener를 쓴다.
     */
    @EventListener
    public void publishRegistration(UserEvent.Registered payload) {
        outboxEventPublisher.publish(NovaEvent.of(UserTopic.REGISTERED, payload));
        log.info("[Producer] 가입 이벤트 저장: {}", payload.userUuid());
    }
}
