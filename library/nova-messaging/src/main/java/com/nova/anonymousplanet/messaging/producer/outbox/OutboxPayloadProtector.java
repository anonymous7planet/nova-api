package com.nova.anonymousplanet.messaging.producer.outbox;


/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.messaging.producer.outbox
 * fileName : OutboxPayloadProtector
 * author : Jinhong Min
 * date : 2026-12-23
 * description :
 * 이벤트 내용을 DB에 저장하기 전에 가리고, 보내기 직전에 되돌린다.
 * 이벤트에 개인정보가 있는 서비스는 암호화하는 빈을 등록한다. 등록하지 않으면 그대로 저장한다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-23      Jinhong Min      최초 생성
 * ==============================================
 */
public interface OutboxPayloadProtector {

    OutboxPayloadProtector NONE = new OutboxPayloadProtector() {
        @Override
        public String protect(String payload) {
            return payload;
        }

        @Override
        public String restore(String stored) {
            return stored;
        }
    };

    String protect(String payload);

    String restore(String stored);
}
