package com.nova.anonymousplanet.auth.configuration.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.configuration.properties
 * fileName : LoginLockProperties
 * author : Jinhong Min
 * date : 2026-12-22
 * description : 로그인 잠금 설정 (nova.auth.login-lock.*). 기본: 15분 안에 5번 틀리면 15분 잠금
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-22      Jinhong Min      최초 생성
 * ==============================================
 */
@ConfigurationProperties(prefix = "nova.auth.login-lock")
public record LoginLockProperties(
        /* 이 횟수만큼 틀리면 잠근다 */
        @DefaultValue("5") int maxFailures,
        /* 실패 횟수를 세는 시간. 첫 실패부터 이 시간이 지나면 다시 0부터 센다 */
        @DefaultValue("15m") Duration failureWindow,
        /* 잠그는 시간 */
        @DefaultValue("15m") Duration lockDuration
) {
    public LoginLockProperties {
        if (maxFailures < 1) {
            throw new IllegalArgumentException("nova.auth.login-lock.max-failures 는 1 이상이어야 합니다: " + maxFailures);
        }
        if (failureWindow.isNegative() || failureWindow.isZero() || lockDuration.isNegative() || lockDuration.isZero()) {
            throw new IllegalArgumentException("nova.auth.login-lock 의 시간 값은 0보다 커야 합니다.");
        }
    }
}
