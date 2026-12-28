package com.nova.anonymousplanet.messaging.topic;

import com.nova.anonymousplanet.messaging.topic.core.NovaTopic;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.messaging.topic
 * fileName : AccountTopic
 * author : Jinhong Min
 * date : 2026-12-28
 * description : 계정이 바뀌었다고 auth 가 다른 서비스에 알리는 토픽
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-28      Jinhong Min      최초 생성
 * ==============================================
 */
@Getter
@RequiredArgsConstructor
public enum AccountTopic implements NovaTopic {

    STATUS_CHANGED("account", "status-change", "정지·해제·탈퇴"),
    LOGGED_IN("account", "login", "로그인"),
    ADDRESS_CHANGED("account", "address-change", "사는 곳 변경"),
    ;

    private final String serviceName;
    private final String eventName;
    private final String description;
}
