package com.nova.anonymousplanet.messaging.consumer;

import com.nova.anonymousplanet.messaging.consumer.idempotency.IdempotentEventExecutor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.messaging.consumer
 * fileName : AbstractEventConsumer
 * author : Jinhong Min
 * date : 2026-02-03
 * description :
 * 파일 하나에 한개의 컨슈머(기능기준)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-02-03      Jinhong Min      최초 생성
 * ==============================================
 */
@Slf4j
public abstract class AbstractEventConsumer<T> {

    private IdempotentEventExecutor idempotentEventExecutor; // 없으면(null) 중복 확인 없이 처리

    @Autowired(required = false)
    void setIdempotentEventExecutor(IdempotentEventExecutor idempotentEventExecutor) {
        this.idempotentEventExecutor = idempotentEventExecutor;
    }

    // 각 서비스에서 구체적으로 구현할 알맹이
    protected abstract void onProcess(T payload);

    protected void handle(T payload) {
        log.info("[nova-messaging] 수신 처리 시작: {}", payload.getClass().getSimpleName());
        try {
            if (idempotentEventExecutor != null) {
                idempotentEventExecutor.execute(payload, () -> onProcess(payload)); // 이미 처리한 이벤트면 건너뛴다
            } else {
                onProcess(payload);
            }
        } catch (Exception e) {
            log.error("[nova-messaging] 수신 처리 중 예외 발생!", e);
            throw e;
        }
    }
}