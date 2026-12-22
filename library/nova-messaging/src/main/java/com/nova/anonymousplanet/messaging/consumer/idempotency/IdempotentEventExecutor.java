package com.nova.anonymousplanet.messaging.consumer.idempotency;

import com.nova.anonymousplanet.messaging.event.NovaEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.support.KafkaUtils;
import org.springframework.transaction.support.TransactionOperations;
import org.springframework.util.StringUtils;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.messaging.consumer.idempotency
 * fileName : IdempotentEventExecutor
 * author : Jinhong Min
 * date : 2026-12-15
 * description :
 * 같은 이벤트가 다시 와도 업무 로직을 한 번만 실행한다.
 * - 처리 기록과 업무 로직을 트랜잭션 하나로 묶는다: 실패하면 기록도 취소되어 재시도할 수 있다
 * - 기록은 구독 그룹별로 남긴다: 다른 서비스가 같은 이벤트를 처리하는 것은 막지 않는다
 * - 메일 발송처럼 되돌릴 수 없는 작업은, 작업 직후 저장 전에 서버가 꺼지면 다시 실행될 수 있다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-15      Jinhong Min      최초 생성
 * ==============================================
 */
@Slf4j
@RequiredArgsConstructor
public class IdempotentEventExecutor {

    private final ProcessedEventStore store;
    private final TransactionOperations transaction;

    public void execute(Object event, Runnable logic) {
        String consumerGroup = KafkaUtils.getConsumerGroupId(); // 리스너 스레드에 spring-kafka가 넣어 둔 값
        if (!(event instanceof NovaEvent<?> novaEvent) || !StringUtils.hasText(novaEvent.eventId())
                || consumerGroup == null) {
            logic.run(); // 고유 번호가 없는 이벤트(이전 버전이 보낸 것 등)는 확인할 수 없으므로 그대로 처리
            return;
        }

        transaction.executeWithoutResult(status -> {
            if (store.markProcessed(consumerGroup, novaEvent.eventId(), novaEvent.topic())) {
                logic.run();
                return;
            }
            log.info("[Event-Consumer] 이미 처리한 이벤트라 건너뜀: eventId={}, topic={}",
                    novaEvent.eventId(), novaEvent.topic());
            if (status.isNewTransaction()) {
                status.setRollbackOnly(); // 저장할 것이 없다 (중복 키 오류 뒤 커밋을 막는 DB도 있다)
            }
        });
    }
}
