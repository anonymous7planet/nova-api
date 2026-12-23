package com.nova.anonymousplanet.auth.service;

import com.nova.anonymousplanet.auth.configuration.properties.LoginLockProperties;
import com.nova.anonymousplanet.auth.exception.AuthErrorCode;
import com.nova.anonymousplanet.auth.exception.user.UserAccountLockedException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.http.HttpStatus;

import java.time.Duration;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.service
 * fileName : LoginAttemptServiceTest
 * author : Jinhong Min
 * date : 2026-12-22
 * description : 로그인 실패 횟수·잠금 단위 테스트 (Redis 는 mock)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-22      Jinhong Min      최초 생성
 * ==============================================
 */
class LoginAttemptServiceTest {

    private static final String HASH = "email-hash";
    private static final String FAILURE_KEY = "auth:login:fail:" + HASH;
    private static final String LOCK_KEY = "auth:login:lock:" + HASH;

    private final StringRedisTemplate redis = mock(StringRedisTemplate.class);
    @SuppressWarnings("unchecked")
    private final ValueOperations<String, String> values = mock(ValueOperations.class);
    private final LoginLockProperties properties = new LoginLockProperties(5, Duration.ofMinutes(15), Duration.ofMinutes(15));
    private final LoginAttemptService service = new LoginAttemptService(redis, properties);

    @BeforeEach
    void setUp() {
        when(redis.opsForValue()).thenReturn(values);
    }

    @Test
    @DisplayName("잠금 키가 있으면 423(AUTH-423-01), 없으면 통과")
    void checkNotLocked() {
        when(redis.hasKey(LOCK_KEY)).thenReturn(true);
        assertThatThrownBy(() -> service.checkNotLocked(HASH))
                .isInstanceOfSatisfying(UserAccountLockedException.class, e -> {
                    assertThat(e.getErrorCode()).isEqualTo(AuthErrorCode.ACCOUNT_LOCKED);
                    assertThat(e.getErrorCode().getStatus()).isEqualTo(HttpStatus.LOCKED);
                });

        when(redis.hasKey(LOCK_KEY)).thenReturn(false);
        assertThatCode(() -> service.checkNotLocked(HASH)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("잠금을 풀면 잠금과 실패 횟수를 모두 지운다")
    void unlock() {
        service.unlock(HASH);

        verify(redis).delete(java.util.List.of(LOCK_KEY, FAILURE_KEY));
    }

    @Test
    @DisplayName("첫 실패에만 횟수의 유효 시간(15분)을 건다")
    void firstFailureSetsWindow() {
        when(values.increment(FAILURE_KEY)).thenReturn(1L);

        assertThat(service.recordFailure(HASH)).isFalse();

        verify(redis).expire(FAILURE_KEY, Duration.ofMinutes(15));
        verify(values, never()).set(anyString(), anyString(), any(Duration.class));
    }

    @Test
    @DisplayName("4번째 실패까지는 잠그지 않고 유효 시간도 다시 걸지 않는다")
    void belowLimitDoesNotLock() {
        when(values.increment(FAILURE_KEY)).thenReturn(4L);

        assertThat(service.recordFailure(HASH)).isFalse();

        verify(redis, never()).expire(anyString(), any(Duration.class));
        verify(values, never()).set(anyString(), anyString(), any(Duration.class));
    }

    @Test
    @DisplayName("5번째 실패에 15분 잠그고 실패 횟수는 지운다")
    void fifthFailureLocks() {
        when(values.increment(FAILURE_KEY)).thenReturn(5L);

        assertThat(service.recordFailure(HASH)).isTrue();

        verify(values).set(LOCK_KEY, "1", Duration.ofMinutes(15));
        verify(redis).delete(FAILURE_KEY);
    }

    @Test
    @DisplayName("로그인에 성공하면 실패 횟수를 지운다")
    void successClearsFailures() {
        service.recordSuccess(HASH);

        verify(redis).delete(FAILURE_KEY);
        verify(redis, never()).delete(LOCK_KEY);
    }

    @Test
    @DisplayName("설정이 없으면 기본값(5번, 15분, 15분)을 쓰고, 설정 값으로 바꿀 수 있다")
    void properties() {
        LoginLockProperties defaults = new Binder(new MapConfigurationPropertySource(Map.of()))
                .bindOrCreate("nova.auth.login-lock", LoginLockProperties.class);
        assertThat(defaults).isEqualTo(new LoginLockProperties(5, Duration.ofMinutes(15), Duration.ofMinutes(15)));

        LoginLockProperties custom = new Binder(new MapConfigurationPropertySource(Map.of(
                "nova.auth.login-lock.max-failures", "3",
                "nova.auth.login-lock.failure-window", "10m",
                "nova.auth.login-lock.lock-duration", "1h")))
                .bindOrCreate("nova.auth.login-lock", LoginLockProperties.class);
        assertThat(custom).isEqualTo(new LoginLockProperties(3, Duration.ofMinutes(10), Duration.ofHours(1)));
    }

    @Test
    @DisplayName("잘못된 설정(0번, 0분)은 서버 시작 때 막는다")
    void rejectsInvalidProperties() {
        assertThatThrownBy(() -> new LoginLockProperties(0, Duration.ofMinutes(15), Duration.ofMinutes(15)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new LoginLockProperties(5, Duration.ZERO, Duration.ofMinutes(15)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new LoginLockProperties(5, Duration.ofMinutes(15), Duration.ofMinutes(-1)))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
