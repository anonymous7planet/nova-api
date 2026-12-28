package com.nova.anonymousplanet.messaging.schema.account;

import java.time.LocalDateTime;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.messaging.schema.account
 * fileName : AccountLoggedInEvent
 * author : Jinhong Min
 * date : 2026-12-28
 * description : 로그인했다. 1시간 안에 다시 로그인하면 보내지 않는다
 * 이벤트는 보낸 순서와 다르게 올 수 있다. 받는 쪽은 lastLoginAt 이 이미 받은 것보다 옛날이면 버린다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-28      Jinhong Min      최초 생성
 * ==============================================
 */
public record AccountLoggedInEvent(
        Long userId,
        LocalDateTime lastLoginAt
) {
}
