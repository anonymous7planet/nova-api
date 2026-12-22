package com.nova.anonymousplanet.messaging.event;


import com.nova.anonymousplanet.messaging.topic.core.NovaTopic;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.messaging.event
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
 * 2026-12-15      Jinhong Min      eventId 추가 (중복 처리 방지)
 * ==============================================
 *
 * @param eventId 이벤트 고유 번호. 같은 메시지가 다시 와도 값이 같다. 이전 버전이 보낸 이벤트는 null
 */
public record NovaEvent<T>(
        String eventId,
        String topic,
        T payload,
        LocalDateTime publishedAt
) {
    public static <T> NovaEvent<T> of(NovaTopic topic, T payload) {
        return new NovaEvent<>(UUID.randomUUID().toString(), topic.getTopic(), payload, LocalDateTime.now());
    }
}
