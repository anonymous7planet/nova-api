package com.nova.anonymousplanet.messaging.event;


import com.nova.anonymousplanet.messaging.topic.core.NovaTopic;

import java.time.LocalDateTime;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.core.event
 * fileName : NovaEvent
 * author : Jinhong Min
 * date : 2026-02-03
 * description :
 * 이벤트 봉투. topic은 토픽 이름 문자열이다.
 * (인터페이스 NovaTopic으로 두면 받는 쪽에서 JSON을 객체로 되돌릴 수 없다)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-02-03      Jinhong Min      최초 생성
 * 2026-12-15      Jinhong Min      topic 타입을 NovaTopic → String(토픽 이름)으로 변경
 * ==============================================
 */
public record NovaEvent<T>(
        String topic,
        T payload,
        LocalDateTime publishedAt
) {
    public static <T> NovaEvent<T> of(NovaTopic topic, T payload) {
        return new NovaEvent<>(topic.getTopic(), payload, LocalDateTime.now());
    }
}
