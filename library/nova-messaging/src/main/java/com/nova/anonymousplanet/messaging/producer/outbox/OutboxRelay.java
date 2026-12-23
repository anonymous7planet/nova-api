package com.nova.anonymousplanet.messaging.producer.outbox;

import com.nova.anonymousplanet.messaging.configuration.NovaKafkaOutboxProperties;
import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.SmartLifecycle;
import org.springframework.dao.DataAccessException;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.messaging.producer.outbox
 * fileName : OutboxRelay
 * author : Jinhong Min
 * date : 2026-12-23
 * description :
 * 편지함(tb_outbox_event)을 주기적으로 보고 이벤트를 보낸다.
 * - 성공하면 표에서 지운다
 * - 실패하면 1초, 2초, 4초... 간격을 늘리며(상한 max-retry-interval) 성공할 때까지 다시 보낸다
 * - 보낸 뒤 지우기 전에 서버가 꺼지면 같은 이벤트를 한 번 더 보낸다. 받는 쪽이 eventId로 거른다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-23      Jinhong Min      최초 생성
 * ==============================================
 */
@Slf4j
@RequiredArgsConstructor
public class OutboxRelay implements SmartLifecycle {

    /** 한 건을 보내는 최대 시간(연결 10초 + 응답 11초)보다 넉넉히 길게 둔다 */
    static final Duration LEASE = Duration.ofMinutes(1);
    private static final int MAX_BACKOFF_SHIFT = 20; // 2의 거듭제곱이 넘치지 않게 막는다

    private final JdbcOutboxStore store;
    private final OutboxMessageSender sender;
    private final OutboxPayloadProtector protector;
    private final NovaKafkaOutboxProperties properties;

    private volatile ScheduledExecutorService scheduler;

    @Override
    public void start() {
        try {
            store.verifyTable();
        } catch (DataAccessException e) {
            throw new IllegalStateException("Outbox에 필요한 tb_outbox_event 표를 읽을 수 없습니다. "
                    + "nova-messaging 의 nova/messaging/outbox-event.sql 을 서비스 DB에 실행하세요.", e);
        }
        long interval = properties.pollInterval().toMillis();
        scheduler = Executors.newSingleThreadScheduledExecutor(
                Thread.ofPlatform().daemon().name("nova-outbox-relay").factory());
        scheduler.scheduleWithFixedDelay(this::relaySafely, interval, interval, TimeUnit.MILLISECONDS);
    }

    private void relaySafely() {
        try {
            relay();
        } catch (Exception e) {
            log.error("[nova-messaging] Outbox 처리 실패 (잠시 뒤 다시 시도)", e); // 예외가 나가면 예약이 끊긴다
        }
    }

    /**
     * 보낼 때가 된 이벤트를 최대 batch-size건 보낸다. 하나라도 실패하면 Kafka가 꺼졌을 수 있으므로 이번 차례를 멈춘다.
     *
     * @return 보낸 건수
     */
    int relay() {
        int sent = 0;
        while (sent < properties.batchSize() && !Thread.currentThread().isInterrupted()) {
            Optional<OutboxMessage> next = store.claimNext(LEASE);
            if (next.isEmpty() || !send(next.get())) {
                break;
            }
            sent++;
        }
        return sent;
    }

    private boolean send(OutboxMessage message) {
        try {
            sender.send(new OutboxMessage(message.id(), message.eventId(), message.topic(),
                    protector.restore(message.payload()), message.traceParent(), message.attempts()));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt(); // 서버 종료 중. 다음에 다시 보낸다
            return false;
        } catch (Exception e) {
            Duration delay = backoff(message.attempts());
            store.retryAfter(message.id(), delay);
            log.error("[nova-messaging] Outbox 전송 실패 | {} | {}초 뒤 다시 시도", message, delay.toSeconds(), e);
            return false;
        }
        store.delete(message.id());
        log.info("[nova-messaging] Outbox 전송 성공 | Topic: {} | eventId: {}", message.topic(), message.eventId());
        return true;
    }

    Duration backoff(int attempts) {
        Duration delay = Duration.ofSeconds(1L << Math.min(attempts, MAX_BACKOFF_SHIFT));
        return delay.compareTo(properties.maxRetryInterval()) < 0 ? delay : properties.maxRetryInterval();
    }

    @Override
    public void stop() {
        ScheduledExecutorService running = scheduler;
        if (running == null) {
            return;
        }
        scheduler = null;
        running.shutdown(); // 보내던 것은 마저 보낸다
        try {
            if (!running.awaitTermination(5, TimeUnit.SECONDS)) {
                running.shutdownNow();
            }
        } catch (InterruptedException e) {
            running.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    @Override
    public boolean isRunning() {
        return scheduler != null;
    }
}
