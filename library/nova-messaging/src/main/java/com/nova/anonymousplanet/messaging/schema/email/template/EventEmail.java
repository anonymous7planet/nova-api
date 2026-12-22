package com.nova.anonymousplanet.messaging.schema.email.template;

import lombok.Getter;

import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.messaging.schema.email.template
 * fileName : EventEmail
 * author : Jinhong Min
 * date : 2026-12-15
 * description : 이벤트 메일. 번호는 고정된 자리이고, 내용과 제목은 서버의 파일을 바꿔서 교체한다. (재배포 없음)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-15      Jinhong Min      최초 생성
 * ==============================================
 */
@Getter
public enum EventEmail implements EmailTemplate {

    EVENT_1("event/event-1", "이벤트 1"),
    EVENT_2("event/event-2", "이벤트 2"),
    EVENT_3("event/event-3", "이벤트 3"),

    ;

    private final String path;
    private final String description;
    private final List<String> requiredVariables;

    EventEmail(String path, String description, String... requiredVariables) {
        this.path = path;
        this.description = description;
        this.requiredVariables = List.of(requiredVariables);
    }
}
