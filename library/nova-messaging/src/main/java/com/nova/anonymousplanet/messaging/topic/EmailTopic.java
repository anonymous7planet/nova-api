package com.nova.anonymousplanet.messaging.topic;

import com.nova.anonymousplanet.messaging.topic.core.NovaTopic;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 메일 토픽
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
