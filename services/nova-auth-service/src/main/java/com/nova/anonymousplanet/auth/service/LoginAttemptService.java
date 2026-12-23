package com.nova.anonymousplanet.auth.service;

import com.nova.anonymousplanet.auth.configuration.properties.LoginLockProperties;
import com.nova.anonymousplanet.auth.exception.user.UserAccountLockedException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.service
 * fileName : LoginAttemptService
 * author : Jinhong Min
 * date : 2026-12-22
 * description : 로그인 실패 횟수와 잠금 (Redis). 이메일 해시마다 센다. 없는 이메일도 똑같이 세서 잠김 응답으로 가입 여부를 알 수 없게 한다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-22      Jinhong Min      최초 생성
 * 2026-12-23      Jinhong Min      잠금 풀기(unlock) 추가
 * ==============================================
 */
@Slf4j
@Service
@RequiredArgsConstructor
@EnableConfigurationProperties(LoginLockProperties.class)
public class LoginAttemptService {

    static final String FAILURE_KEY = "auth:login:fail:";
    static final String LOCK_KEY = "auth:login:lock:";

    private final StringRedisTemplate redis;
    private final LoginLockProperties properties;

    /** 잠겨 있으면 423 (AUTH-423-01). 비밀번호를 비교하기 전에 부른다 */
    public void checkNotLocked(String emailHash) {
        if (Boolean.TRUE.equals(redis.hasKey(LOCK_KEY + emailHash))) {
            throw new UserAccountLockedException();
        }
    }

    /**
     * 실패 한 번 기록. 정한 횟수에 닿으면 잠그고 횟수는 지운다.
     *
     * @return 이번 실패로 잠겼으면 true
     */
    public boolean recordFailure(String emailHash) {
        String failureKey = FAILURE_KEY + emailHash;
        Long failures = redis.opsForValue().increment(failureKey);
        if (failures != null && failures == 1) {
            redis.expire(failureKey, properties.failureWindow());
        }
        if (failures != null && failures >= properties.maxFailures()) {
            redis.opsForValue().set(LOCK_KEY + emailHash, "1", properties.lockDuration());
            redis.delete(failureKey);
            log.warn("로그인 {}회 실패로 {} 동안 잠금", failures, properties.lockDuration());
            return true;
        }
        return false;
    }

    /** 로그인 성공: 실패 횟수를 지운다 */
    public void recordSuccess(String emailHash) {
        redis.delete(FAILURE_KEY + emailHash);
    }

    /** 잠금과 실패 횟수를 모두 지운다. 이메일로 본인을 확인하고 비밀번호를 새로 정했을 때 부른다 */
    public void unlock(String emailHash) {
        redis.delete(List.of(LOCK_KEY + emailHash, FAILURE_KEY + emailHash));
    }
}
