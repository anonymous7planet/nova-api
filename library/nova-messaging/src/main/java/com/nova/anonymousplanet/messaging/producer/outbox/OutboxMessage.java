package com.nova.anonymousplanet.messaging.producer.outbox;


/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.messaging.producer.outbox
 * fileName : OutboxMessage
 * author : Jinhong Min
 * date : 2026-12-23
 * description :
 * 보낼 편지함(tb_outbox_event)에서 꺼낸 이벤트 한 건
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-23      Jinhong Min      최초 생성
 * ==============================================
 *
 * @param id          표의 번호
 * @param eventId     이벤트 고유 번호 (NovaEvent.eventId). 받는 쪽이 중복을 거르는 데 쓴다
 * @param topic       보낼 토픽
 * @param payload     이벤트 전체 JSON
 * @param traceParent 이벤트를 만든 요청의 추적 번호. 추적을 쓰지 않으면 null
 * @param attempts    지금까지 실패한 횟수
 */
public record OutboxMessage(
        long id,
        String eventId,
        String topic,
        String payload,
        String traceParent,
        int attempts
) {
    /** 내용(payload)에는 개인정보가 있을 수 있어 로그에 남지 않게 뺀다 */
    @Override
    public String toString() {
        return "OutboxMessage[id=%d, eventId=%s, topic=%s, attempts=%d]".formatted(id, eventId, topic, attempts);
    }
}
