package com.nova.anonymousplanet.messaging.producer.outbox;


/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.messaging.producer.outbox
 * fileName : OutboxTraceParent
 * author : Jinhong Min
 * date : 2026-12-23
 * description :
 * 지금 요청의 추적 번호(traceparent 헤더 값)를 알려 준다.
 * 나중에 다른 스레드가 보내더라도 원래 요청과 이어 보기 위해 이벤트와 함께 저장한다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-23      Jinhong Min      최초 생성
 * ==============================================
 */
@FunctionalInterface
public interface OutboxTraceParent {

    String HEADER = "traceparent";

    /** 추적 중이 아니면 null */
    String current();
}
