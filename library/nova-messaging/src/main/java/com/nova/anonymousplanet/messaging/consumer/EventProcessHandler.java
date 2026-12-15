package com.nova.anonymousplanet.messaging.consumer;

import com.nova.anonymousplanet.messaging.consumer.idempotency.IdempotentEventExecutor;
import lombok.extern.slf4j.Slf4j;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.messaging.consumer
 * fileName : EventProcessHandler
 * author : Jinhong Min
 * date : 2026-03-18
 * description :
 * 파일 하나에 여러개의 컨슈머 (도메인기준)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-03-18      Jinhong Min      최초 생성
 * ==============================================
 */
@Slf4j
public class EventProcessHandler {

    private final IdempotentEventExecutor idempotentEventExecutor; // 없으면(null) 중복 확인 없이 처리

    public EventProcessHandler() {
        this(null);
    }

    public EventProcessHandler(IdempotentEventExecutor idempotentEventExecutor) {
        this.idempotentEventExecutor = idempotentEventExecutor;
    }

    /**
     * 공통 로깅 및 예외 처리를 수행하며 비즈니스 로직을 실행합니다.
     * 이미 처리한 NovaEvent(같은 eventId)면 로직을 실행하지 않습니다.
     * @param event 수신된 이벤트 객체 (로깅용)
     * @param logic 실행할 실제 비즈니스 로직
     */
    public <T> void handle(T event, Runnable logic) {
        String eventName = event.getClass().getSimpleName();

        log.info("[Event-Consumer] >>> Start: {}", eventName);

        try {
            if (idempotentEventExecutor != null) {
                idempotentEventExecutor.execute(event, logic);
            } else {
                logic.run(); // 실제 서비스 로직 실행
            }
            log.info("[Event-Consumer] <<< Success: {}", eventName);
        } catch (Exception e) {
            log.error("[Event-Consumer] !!! Failed: {} | Reason: {}", eventName, e.getMessage(), e);
            // 예외를 다시 던져야 공통 에러 처리기(NovaKafkaAutoConfiguration)가 재시도하고 DLT로 보낸다
            throw e;
        }
    }
}
