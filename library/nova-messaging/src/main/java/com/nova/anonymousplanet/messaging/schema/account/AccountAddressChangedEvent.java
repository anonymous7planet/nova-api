package com.nova.anonymousplanet.messaging.schema.account;

import java.time.Instant;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.messaging.schema.account
 * fileName : AccountAddressChangedEvent
 * author : Jinhong Min
 * date : 2026-12-28
 * description : 사는 곳을 바꿨다. 시/도와 구/군은 암호문이다 (모든 서비스가 같은 키를 쓴다)
 * 이벤트는 보낸 순서와 다르게 올 수 있다. 받는 쪽은 changedAt 이 이미 받은 것보다 옛날이면 버린다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-28      Jinhong Min      최초 생성
 * ==============================================
 */
public record AccountAddressChangedEvent(
        Long userId,
        String city,
        String cityHash,
        String district,
        Instant changedAt
) {

    @Override
    public String toString() { // 로그에 주소 값이 남지 않게 한다
        return "AccountAddressChangedEvent[userId=" + userId + "]";
    }
}
