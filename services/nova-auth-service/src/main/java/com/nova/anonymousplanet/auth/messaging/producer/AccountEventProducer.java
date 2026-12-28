package com.nova.anonymousplanet.auth.messaging.producer;

import com.nova.anonymousplanet.auth.service.AccountEvent;
import com.nova.anonymousplanet.messaging.event.NovaEvent;
import com.nova.anonymousplanet.messaging.producer.outbox.OutboxEventPublisher;
import com.nova.anonymousplanet.messaging.schema.account.AccountAddressChangedEvent;
import com.nova.anonymousplanet.messaging.schema.account.AccountLoggedInEvent;
import com.nova.anonymousplanet.messaging.schema.account.AccountStatusChangedEvent;
import com.nova.anonymousplanet.messaging.topic.AccountTopic;
import java.time.Clock;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.messaging.producer
 * fileName : AccountEventProducer
 * author : Jinhong Min
 * date : 2026-12-28
 * description : 계정이 바뀌면 다른 서비스가 자기 표의 사본을 맞추도록 Kafka 로 알린다.
 * 계정과 같은 트랜잭션에서 Outbox 에 저장하므로 계정이 취소되면 함께 취소되고, Kafka 가 꺼져 있어도 나중에 보내진다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-28      Jinhong Min      최초 생성
 * ==============================================
 */
@Component
@RequiredArgsConstructor
public class AccountEventProducer {

    private final OutboxEventPublisher outboxEventPublisher;
    private final Clock clock;

    @EventListener
    public void publish(AccountEvent event) {
        switch (event) {
            case AccountEvent.StatusChanged e -> send(AccountTopic.STATUS_CHANGED,
                    new AccountStatusChangedEvent(e.userId(), e.status(), e.withdrawnAt(), clock.instant()));
            case AccountEvent.LoggedIn e -> send(AccountTopic.LOGGED_IN, new AccountLoggedInEvent(e.userId(), e.lastLoginAt()));
            case AccountEvent.AddressChanged e -> send(AccountTopic.ADDRESS_CHANGED,
                    new AccountAddressChangedEvent(e.userId(), e.city(), e.cityHash(), e.district(), clock.instant()));
            // 신고 횟수는 신고를 받은 회원 서비스가 자기 사본을 직접 올린다
            case AccountEvent.Reported e -> { }
            // 해시가 없던 옛 계정을 채울 때만 생긴다. 회원 서비스는 해시가 있는 계정만 복사한다
            case AccountEvent.CityHashFilled e -> { }
        }
    }

    private void send(AccountTopic topic, Object payload) {
        outboxEventPublisher.publish(NovaEvent.of(topic, payload));
    }
}
