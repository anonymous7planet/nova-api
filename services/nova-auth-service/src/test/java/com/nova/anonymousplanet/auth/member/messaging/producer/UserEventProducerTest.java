package com.nova.anonymousplanet.auth.member.messaging.producer;

import com.nova.anonymousplanet.messaging.event.NovaEvent;
import com.nova.anonymousplanet.messaging.producer.NovaEventPublisher;
import com.nova.anonymousplanet.sample.event.UserEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.core.task.TaskExecutor;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.after;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;

/**
 * 가입 이벤트를 언제 Kafka로 보내는지 확인한다. (DB·Kafka 없이 트랜잭션 흐름만 흉내 낸다)
 */
@SpringJUnitConfig(UserEventProducerTest.TestApp.class)
class UserEventProducerTest {

    private static final String TOPIC = "nova.user.registration.v1";

    @MockitoBean private NovaEventPublisher novaEventPublisher;
    @Autowired private ApplicationEventPublisher eventPublisher;
    @Autowired private PlatformTransactionManager transactionManager;

    private final UserEvent.Registered registered =
            new UserEvent.Registered("uuid-1", "user@example.com", LocalDateTime.of(2026, 12, 15, 10, 0));
    private TransactionTemplate transaction;

    @BeforeEach
    void setUp() {
        transaction = new TransactionTemplate(transactionManager);
    }

    @Test
    @DisplayName("저장이 확정되면 가입 토픽으로 한 번 보내고, 확정되기 전에는 보내지 않는다")
    void publishesAfterCommit() {
        transaction.executeWithoutResult(status -> {
            eventPublisher.publishEvent(registered);
            verify(novaEventPublisher, after(200).never()).publish(any(), any());
        });

        ArgumentCaptor<Object> sent = ArgumentCaptor.forClass(Object.class);
        verify(novaEventPublisher, timeout(5000)).publish(eq(TOPIC), sent.capture());
        assertThat(((NovaEvent<?>) sent.getValue()).payload()).isEqualTo(registered);
    }

    @Test
    @DisplayName("저장이 취소되면 보내지 않는다")
    void doesNotPublishAfterRollback() {
        transaction.executeWithoutResult(status -> {
            eventPublisher.publishEvent(registered);
            status.setRollbackOnly();
        });

        verify(novaEventPublisher, after(300).never()).publish(any(), any());
    }

    @Test
    @DisplayName("Kafka가 응답하지 않아도 가입 처리는 기다리지 않는다")
    void doesNotBlockCaller() throws Exception {
        CountDownLatch kafkaBack = new CountDownLatch(1);
        CountDownLatch started = new CountDownLatch(1);
        doAnswer(invocation -> {
            started.countDown();
            return kafkaBack.await(30, TimeUnit.SECONDS);
        }).when(novaEventPublisher).publish(any(), any());

        transaction.executeWithoutResult(status -> eventPublisher.publishEvent(registered));

        // 여기까지 왔다면 발행이 끝나지 않았는데도(kafkaBack 이 닫혀 있음) 가입 처리가 먼저 끝난 것이다
        assertThat(kafkaBack.getCount()).isEqualTo(1);
        assertThat(started.await(5, TimeUnit.SECONDS)).isTrue();
        kafkaBack.countDown();
    }

    @Configuration
    @EnableAsync
    @EnableTransactionManagement
    @Import(UserEventProducer.class)
    static class TestApp {

        @Bean
        TaskExecutor taskExecutor() {
            return new ThreadPoolTaskExecutor();
        }

        /** DB 없이 시작·확정·취소만 흉내 낸다 */
        @Bean
        PlatformTransactionManager transactionManager() {
            return new AbstractPlatformTransactionManager() {
                @Override
                protected Object doGetTransaction() {
                    return new Object();
                }

                @Override
                protected void doBegin(Object transaction, TransactionDefinition definition) {
                }

                @Override
                protected void doCommit(DefaultTransactionStatus status) {
                }

                @Override
                protected void doRollback(DefaultTransactionStatus status) {
                }
            };
        }
    }
}
