package com.nova.anonymousplanet.messaging.producer.outbox;


/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.messaging.producer.outbox
 * fileName : OutboxMessageSender
 * author : Jinhong Min
 * date : 2026-12-23
 * description :
 * 편지함에서 꺼낸 이벤트를 실제로 보내는 곳. 기본은 Kafka이고, 빈을 등록하면 바꿀 수 있다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-23      Jinhong Min      최초 생성
 * ==============================================
 */
public interface OutboxMessageSender {

    /**
     * 보내고, 받았다는 응답까지 확인한다. 정상으로 끝나면 편지함에서 지워지므로 실패하면 반드시 예외를 던진다.
     */
    void send(OutboxMessage message) throws Exception;
}
