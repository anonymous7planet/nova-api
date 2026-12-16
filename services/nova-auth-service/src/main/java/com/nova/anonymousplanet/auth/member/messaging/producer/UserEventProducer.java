package com.nova.anonymousplanet.auth.member.messaging.producer;

import com.nova.anonymousplanet.sample.topic.UserTopic;
import com.nova.anonymousplanet.messaging.event.NovaEvent;
import com.nova.anonymousplanet.messaging.producer.NovaEventPublisher;
import com.nova.anonymousplanet.sample.event.UserEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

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
 * ==============================================
 */

@Slf4j
@Component
@RequiredArgsConstructor
public class UserEventProducer {

    private final NovaEventPublisher novaEventPublisher;

    /**
     * 회원가입 이벤트 발행
     * - AFTER_COMMIT: 가입이 DB에 확정된 뒤에만 보낸다. 가입이 취소되면 보내지 않는다.
     * - @Async: Kafka가 느리거나 꺼져 있어도 가입 응답은 기다리지 않는다.
     * - 발행에 실패하면 로그만 남고 다시 보내지 않는다. 가입은 이미 끝났으므로 그대로 성공이다.
     */
    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void publishRegistration(UserEvent.Registered payload) {
        NovaEvent<UserEvent.Registered> event = NovaEvent.of(UserTopic.REGISTERED, payload);
        // userUuid를 Key로 사용하여 순서 보장
        novaEventPublisher.publish(event.topic(), event);
        log.info("[Producer] 가입 이벤트 발행 요청: {}", payload.userUuid());
    }
}
