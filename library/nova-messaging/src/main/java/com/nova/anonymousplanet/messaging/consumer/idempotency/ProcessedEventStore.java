package com.nova.anonymousplanet.messaging.consumer.idempotency;

import java.time.LocalDateTime;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.messaging.consumer.idempotency
 * fileName : ProcessedEventStore
 * author : Jinhong Min
 * date : 2026-12-15
 * description : 처리한 이벤트의 고유 번호를 적어 두는 곳. 다른 저장소를 쓰려면 이 타입의 빈을 등록한다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-15      Jinhong Min      최초 생성
 * ==============================================
 */
public interface ProcessedEventStore {

    /**
     * 처리 기록을 남긴다. 업무 로직과 같은 트랜잭션에서 호출해야 한다.
     *
     * @return 처음 처리하는 이벤트면 true, 이미 기록이 있으면 false
     */
    boolean markProcessed(String consumerGroup, String eventId, String topic);

    /**
     * 오래된 기록을 지운다.
     *
     * @return 지운 개수
     */
    int deleteProcessedBefore(LocalDateTime time);
}
