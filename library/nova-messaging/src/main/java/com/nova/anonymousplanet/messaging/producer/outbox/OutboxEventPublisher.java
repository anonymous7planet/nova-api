package com.nova.anonymousplanet.messaging.producer.outbox;

import com.nova.anonymousplanet.messaging.event.NovaEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import tools.jackson.databind.json.JsonMapper;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.messaging.producer.outbox
 * fileName : OutboxEventPublisher
 * author : Jinhong Min
 * date : 2026-12-23
 * description :
 * 이벤트를 Kafka로 바로 보내지 않고 보낼 편지함(tb_outbox_event)에 넣는다. 실제 전송은 OutboxRelay가 한다.
 * 업무 데이터와 같은 트랜잭션으로 저장하므로 둘 다 저장되거나 둘 다 취소된다.
 * (NovaEventPublisher는 바로 보낸다. Kafka가 꺼져 있으면 그 이벤트는 사라진다)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-23      Jinhong Min      최초 생성
 * ==============================================
 */
@RequiredArgsConstructor
public class OutboxEventPublisher {

    private final JdbcOutboxStore store;
    private final JsonMapper jsonMapper;
    private final OutboxPayloadProtector protector;
    private final OutboxTraceParent traceParent;

    /**
     * @throws IllegalStateException 트랜잭션 밖에서 불렀을 때. 업무 데이터와 함께 저장된다는 보장이 없으므로 막는다
     */
    public void publish(NovaEvent<?> event) {
        if (!TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new IllegalStateException("OutboxEventPublisher 는 트랜잭션(@Transactional) 안에서 불러야 합니다. topic=" + event.topic());
        }
        store.save(event.eventId(), event.topic(), protector.protect(jsonMapper.writeValueAsString(event)), traceParent.current());
    }
}
