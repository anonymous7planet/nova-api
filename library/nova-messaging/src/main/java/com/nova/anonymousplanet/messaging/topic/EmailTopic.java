package com.nova.anonymousplanet.messaging.topic;

import com.nova.anonymousplanet.messaging.topic.core.NovaTopic;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.messaging.topic
 * fileName : EmailTopic
 * author : Jinhong Min
 * date : 2026-12-15
 * description : 메일 토픽
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-15      Jinhong Min      최초 생성
 * ==============================================
 */
@Getter
@RequiredArgsConstructor
public enum EmailTopic implements NovaTopic {

    SEND_REQUESTED("email", "send-request", "메일 발송 요청"),

    ;

    private final String serviceName;
    private final String eventName;
    private final String description;
}
