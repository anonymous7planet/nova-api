package com.nova.anonymousplanet.auth.member.messaging.producer;

import com.nova.anonymousplanet.messaging.event.NovaEvent;
import com.nova.anonymousplanet.messaging.producer.outbox.OutboxEventPublisher;
import com.nova.anonymousplanet.sample.event.UserEvent;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

/**
 * 가입 이벤트를 Outbox에 넘기는지 확인한다.
 * 저장·취소·재시도는 nova-messaging의 NovaKafkaOutboxAutoConfigurationTest와 AuthFlowIntegrationTest가 확인한다.
 */
@SpringJUnitConfig(UserEventProducerTest.TestApp.class)
class UserEventProducerTest {

    @MockitoBean private OutboxEventPublisher outboxEventPublisher;
    @Autowired private ApplicationEventPublisher eventPublisher;

    private final UserEvent.Registered registered =
            new UserEvent.Registered("uuid-1", "user@example.com", LocalDateTime.of(2026, 12, 15, 10, 0));

    @Test
    @DisplayName("가입 처리와 같은 흐름에서 바로 Outbox에 가입 토픽으로 저장한다")
    void savesToOutbox() {
        eventPublisher.publishEvent(registered);

        ArgumentCaptor<NovaEvent<?>> saved = ArgumentCaptor.captor();
        verify(outboxEventPublisher).publish(saved.capture());
        assertThat(saved.getValue().topic()).isEqualTo("nova.user.registration.v1");
        assertThat(saved.getValue().payload()).isEqualTo(registered);
        assertThat(saved.getValue().eventId()).isNotBlank();
    }

    @Test
    @DisplayName("Outbox 저장에 실패하면 예외가 가입 처리로 전달되어 가입도 취소된다")
    void failureReachesSignup() {
        doThrow(new IllegalStateException("저장 실패")).when(outboxEventPublisher).publish(any());

        assertThatThrownBy(() -> eventPublisher.publishEvent(registered)).hasMessageContaining("저장 실패");
    }

    @Configuration(proxyBeanMethods = false)
    @Import(UserEventProducer.class)
    static class TestApp {
    }
}
