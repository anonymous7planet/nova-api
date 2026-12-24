package com.nova.anonymousplanet.messaging.schema.activity;

import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.model.activity.ActivityChange;

import java.time.Instant;
import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.messaging.schema.activity
 * fileName : AdminActivityEvent
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 관리자 활동 한 건. 활동 기록 표가 없는 서비스가 auth 로 보낸다. 비밀번호·토큰·연락처는 넣지 않는다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
public record AdminActivityEvent(
        Instant occurredAt,   // 일시. 서버 시간대가 달라도 같은 때를 가리키도록 Instant 를 쓴다
        String adminUuid,
        UserRoleCode adminRole,
        String action,
        String actionName,
        String target,
        String reason,
        List<ActivityChange> changes,
        String method,
        String path,
        int status,
        String errorCode,
        String ipAddress
) {
}
