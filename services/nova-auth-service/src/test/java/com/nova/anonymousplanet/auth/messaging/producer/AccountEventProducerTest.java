package com.nova.anonymousplanet.auth.messaging.producer;

import com.nova.anonymousplanet.auth.service.AccountEvent;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.messaging.event.NovaEvent;
import com.nova.anonymousplanet.messaging.producer.outbox.OutboxEventPublisher;
import com.nova.anonymousplanet.messaging.schema.account.AccountAddressChangedEvent;
import com.nova.anonymousplanet.messaging.schema.account.AccountLoggedInEvent;
import com.nova.anonymousplanet.messaging.schema.account.AccountStatusChangedEvent;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.messaging.producer
 * fileName : AccountEventProducerTest
 * author : Jinhong Min
 * date : 2026-12-28
 * description : 계정 이벤트 발행
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-28      Jinhong Min      최초 생성
 * ==============================================
 */
class AccountEventProducerTest {

    private static final Instant NOW = Instant.parse("2026-12-28T01:00:00Z");
    private static final LocalDateTime TIME = LocalDateTime.of(2026, 12, 28, 10, 0);

    private final OutboxEventPublisher outbox = mock(OutboxEventPublisher.class);
    private final AccountEventProducer producer = new AccountEventProducer(outbox, Clock.fixed(NOW, ZoneId.of("Asia/Seoul")));

    @Test
    @DisplayName("상태 변경은 바뀐 시각과 함께 보낸다")
    void status() {
        producer.publish(new AccountEvent.StatusChanged(1L, UserStatusCode.WITHDRAWN, TIME));
        assertSent("nova.account.status-change.v1", new AccountStatusChangedEvent(1L, UserStatusCode.WITHDRAWN, TIME, NOW));
    }

    @Test
    @DisplayName("로그인")
    void login() {
        producer.publish(new AccountEvent.LoggedIn(1L, TIME));
        assertSent("nova.account.login.v1", new AccountLoggedInEvent(1L, TIME));
    }

    @Test
    @DisplayName("사는 곳은 암호문 그대로 보낸다")
    void address() {
        producer.publish(new AccountEvent.AddressChanged(1L, "enc-city", "hash", "enc-district"));
        assertSent("nova.account.address-change.v1", new AccountAddressChangedEvent(1L, "enc-city", "hash", "enc-district", NOW));
    }

    @Test
    @DisplayName("신고 횟수와 해시 채우기는 보내지 않는다")
    void notSent() {
        producer.publish(new AccountEvent.Reported(1L));
        producer.publish(new AccountEvent.CityHashFilled(1L, "enc-city", "hash"));
        verifyNoInteractions(outbox);
    }

    private void assertSent(String topic, Object payload) {
        ArgumentCaptor<NovaEvent<?>> event = ArgumentCaptor.captor();
        verify(outbox).publish(event.capture());
        assertThat(event.getValue().topic()).isEqualTo(topic);
        assertThat(event.getValue().payload()).isEqualTo(payload);
    }
}
