package com.nova.anonymousplanet.messaging.schema.account;

import com.nova.anonymousplanet.core.constant.UserStatusCode;
import java.time.Instant;
import java.time.LocalDateTime;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.messaging.schema.account
 * fileName : AccountStatusChangedEvent
 * author : Jinhong Min
 * date : 2026-12-28
 * description : 계정 상태가 바뀌었다 (정지·해제·탈퇴)
 * 이벤트는 보낸 순서와 다르게 올 수 있다. 받는 쪽은 changedAt 이 이미 받은 것보다 옛날이면 버린다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-28      Jinhong Min      최초 생성
 * ==============================================
 */
public record AccountStatusChangedEvent(
        Long userId,
        UserStatusCode status,
        LocalDateTime withdrawnAt, // 탈퇴한 계정만 있다
        Instant changedAt
) {
}
