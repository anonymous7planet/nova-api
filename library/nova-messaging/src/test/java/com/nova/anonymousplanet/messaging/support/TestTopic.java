package com.nova.anonymousplanet.messaging.support;

import com.nova.anonymousplanet.messaging.topic.core.NovaTopic;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 테스트 전용 토픽
 */
@Getter
@RequiredArgsConstructor
public enum TestTopic implements NovaTopic {

    CREATED("test", "create", "테스트 이벤트"),

    ;

    private final String serviceName;
    private final String eventName;
    private final String description;
}
