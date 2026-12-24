package com.nova.anonymousplanet.messaging.topic;

import com.nova.anonymousplanet.messaging.topic.core.NovaTopic;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.messaging.topic
 * fileName : AdminActivityTopic
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 관리자 활동 기록 토픽
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
@Getter
@RequiredArgsConstructor
public enum AdminActivityTopic implements NovaTopic {

    RECORDED("admin", "activity", "관리자 활동 기록"),
    ;

    private final String serviceName;
    private final String eventName;
    private final String description;
}
