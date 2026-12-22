package com.nova.anonymousplanet.messaging.consumer.idempotency;

import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcOperations;

import java.time.LocalDateTime;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.messaging.consumer.idempotency
 * fileName : JdbcProcessedEventStore
 * author : Jinhong Min
 * date : 2026-12-15
 * description :
 * 서비스 DB의 tb_processed_event 표에 기록한다.
 * 먼저 조회하지 않고 바로 넣어 본다. 두 곳에서 동시에 처리해도 기본 키가 하나만 통과시킨다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-15      Jinhong Min      최초 생성
 * ==============================================
 */
@RequiredArgsConstructor
public class JdbcProcessedEventStore implements ProcessedEventStore {

    private final JdbcOperations jdbc;

    @Override
    public boolean markProcessed(String consumerGroup, String eventId, String topic) {
        try {
            jdbc.update("INSERT INTO tb_processed_event (consumer_group, event_id, topic, processed_at) VALUES (?, ?, ?, ?)",
                    consumerGroup, eventId, topic, LocalDateTime.now());
            return true;
        } catch (DuplicateKeyException e) {
            return false;
        }
    }

    @Override
    public int deleteProcessedBefore(LocalDateTime time) {
        return jdbc.update("DELETE FROM tb_processed_event WHERE processed_at < ?", time);
    }
}
