package com.nova.anonymousplanet.member.socket;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/** auth 가 Redis 에 저장한 로그인 세션(refresh:{userUuid}, 필드는 기기 ID)이 남아 있는지 본다. 값은 읽지 않는다 */
@Component
@RequiredArgsConstructor
public class LoginSessionChecker {

    private static final String KEY_PREFIX = "refresh:";

    private final StringRedisTemplate redisTemplate;

    public boolean isLoggedIn(String userUuid, String deviceId) {
        return redisTemplate.opsForHash().hasKey(KEY_PREFIX + userUuid, deviceId);
    }
}
