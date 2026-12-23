package com.nova.anonymousplanet.auth.service;

import com.nova.anonymousplanet.auth.configuration.properties.EmailVerificationProperties;
import com.nova.anonymousplanet.auth.exception.verification.ExpiredVerificationCodeException;
import com.nova.anonymousplanet.auth.exception.verification.InvalidVerificationCodeException;
import com.nova.anonymousplanet.auth.exception.verification.VerificationRequestLimitException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

import static com.nova.anonymousplanet.auth.constant.VerificationPurposeCode.PASSWORD_RESET;
import static com.nova.anonymousplanet.auth.constant.VerificationPurposeCode.SIGNUP;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** 이메일 인증번호 발급·확인 (Redis 는 Map 으로 흉내 낸다. 시간이 지난 것은 키를 지워서 나타낸다) */
class EmailVerificationServiceTest {

    private static final String HASH = "email-hash";
    private static final String PREFIX = "auth:verify:PASSWORD_RESET:";

    private final Map<String, String> store = new HashMap<>();
    private final Map<String, Duration> ttl = new HashMap<>();
    private final StringRedisTemplate redis = mock(StringRedisTemplate.class);
    @SuppressWarnings("unchecked")
    private final ValueOperations<String, String> values = mock(ValueOperations.class);
    private final EmailVerificationService service = new EmailVerificationService(redis,
            new EmailVerificationProperties(Duration.ofMinutes(5), 5, Duration.ofSeconds(60), 5, Duration.ofHours(1)));

    @BeforeEach
    void setUp() {
        when(redis.opsForValue()).thenReturn(values);
        when(values.get(anyString())).thenAnswer(call -> store.get(call.<String>getArgument(0)));
        doAnswer(call -> {
            store.put(call.getArgument(0), call.getArgument(1));
            ttl.put(call.getArgument(0), call.getArgument(2));
            return null;
        }).when(values).set(anyString(), anyString(), any(Duration.class));
        when(values.setIfAbsent(anyString(), anyString(), any(Duration.class))).thenAnswer(call -> {
            ttl.putIfAbsent(call.getArgument(0), call.getArgument(2));
            return store.putIfAbsent(call.getArgument(0), call.getArgument(1)) == null;
        });
        when(values.increment(anyString())).thenAnswer(call ->
                Long.valueOf(store.merge(call.getArgument(0), "1", (old, one) -> String.valueOf(Long.parseLong(old) + 1))));
        when(redis.expire(anyString(), any(Duration.class))).thenAnswer(call -> {
            ttl.put(call.getArgument(0), call.getArgument(1));
            return true;
        });
        when(redis.delete(anyString())).thenAnswer(call -> store.remove(call.<String>getArgument(0)) != null);
    }

    private String issue() {
        return service.issue(PASSWORD_RESET, HASH);
    }

    private void verify(String code) {
        service.verify(PASSWORD_RESET, HASH, code);
    }

    /** 60초가 지난 것으로 만든다 */
    private void passResendInterval() {
        store.remove(PREFIX + "wait:" + HASH);
    }

    private static String wrong(String code) {
        return code.equals("000000") ? "000001" : "000000";
    }

    @Test
    @DisplayName("숫자 6자리를 만들고 5분 동안 저장한다. 맞는 번호는 통과한다")
    void issueAndVerify() {
        String code = issue();

        assertThat(code).matches("[0-9]{6}");
        assertThat(ttl).containsEntry(PREFIX + "code:" + HASH, Duration.ofMinutes(5))
                .containsEntry(PREFIX + "wait:" + HASH, Duration.ofSeconds(60))
                .containsEntry(PREFIX + "daily:" + HASH, Duration.ofDays(1));
        assertThatCode(() -> verify(code)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("틀린 번호는 AUTH-400-04. 5번 틀린 뒤에는 맞는 번호도 AUTH-400-05")
    void attemptsAreLimited() {
        String code = issue();
        for (int i = 0; i < 5; i++) {
            assertThatThrownBy(() -> verify(wrong(code))).isInstanceOf(InvalidVerificationCodeException.class);
        }

        assertThatThrownBy(() -> verify(code)).isInstanceOf(ExpiredVerificationCodeException.class);
        assertThat(store).doesNotContainKey(PREFIX + "code:" + HASH);
    }

    @Test
    @DisplayName("4번 틀려도 5번째에 맞으면 통과한다")
    void lastAttemptSucceeds() {
        String code = issue();
        for (int i = 0; i < 4; i++) {
            assertThatThrownBy(() -> verify(wrong(code))).isInstanceOf(InvalidVerificationCodeException.class);
        }

        assertThatCode(() -> verify(code)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("요청하지 않았거나 만료된 번호는 AUTH-400-05")
    void missingCode() {
        assertThatThrownBy(() -> verify("123456")).isInstanceOf(ExpiredVerificationCodeException.class);
    }

    @Test
    @DisplayName("버린 번호는 다시 쓸 수 없고, 두 번 버릴 수도 없다")
    void consumeOnce() {
        String code = issue();
        service.consume(PASSWORD_RESET, HASH);

        assertThatThrownBy(() -> verify(code)).isInstanceOf(ExpiredVerificationCodeException.class);
        assertThatThrownBy(() -> service.consume(PASSWORD_RESET, HASH)).isInstanceOf(ExpiredVerificationCodeException.class);
    }

    @Test
    @DisplayName("60초 안에 다시 요청하면 AUTH-429-01 이고, 앞의 번호는 그대로 쓸 수 있다")
    void resendInterval() {
        String code = issue();

        assertThatThrownBy(this::issue).isInstanceOf(VerificationRequestLimitException.class);
        assertThatCode(() -> verify(code)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("하루에 5번까지만 요청할 수 있다")
    void dailyLimit() {
        for (int i = 0; i < 5; i++) {
            issue();
            passResendInterval();
        }

        assertThatThrownBy(this::issue).isInstanceOf(VerificationRequestLimitException.class);
    }

    @Test
    @DisplayName("번호를 새로 받으면 틀린 횟수가 다시 0부터다")
    void newCodeResetsAttempts() {
        String first = issue();
        for (int i = 0; i < 5; i++) {
            assertThatThrownBy(() -> verify(wrong(first))).isInstanceOf(InvalidVerificationCodeException.class);
        }
        passResendInterval();

        String second = issue();

        assertThatCode(() -> verify(second)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("번호를 확인하면 1시간짜리 확인증을 주고 번호는 버린다. 확인증은 그 이메일·그 용도에만 맞는다")
    void confirmGivesTicket() {
        String code = service.issue(SIGNUP, HASH);

        String ticket = service.confirm(SIGNUP, HASH, code);

        assertThat(ttl).containsEntry("auth:verify:SIGNUP:ticket:" + HASH, Duration.ofHours(1));
        assertThat(service.isValidTicket(SIGNUP, HASH, ticket)).isTrue();
        assertThat(service.isValidTicket(SIGNUP, "other-hash", ticket)).as("다른 이메일").isFalse();
        assertThat(service.isValidTicket(PASSWORD_RESET, HASH, ticket)).as("다른 용도").isFalse();
        assertThat(service.isValidTicket(SIGNUP, HASH, ticket + "x")).as("틀린 값").isFalse();
        assertThat(service.isValidTicket(SIGNUP, HASH, null)).as("없음").isFalse();
        assertThatThrownBy(() -> service.confirm(SIGNUP, HASH, code)).as("쓴 번호").isInstanceOf(ExpiredVerificationCodeException.class);

        service.removeTicket(SIGNUP, HASH);
        assertThat(service.isValidTicket(SIGNUP, HASH, ticket)).as("버린 확인증").isFalse();
    }

    @Test
    @DisplayName("번호가 틀리면 확인증을 주지 않는다")
    void wrongCodeGivesNoTicket() {
        String code = service.issue(SIGNUP, HASH);

        assertThatThrownBy(() -> service.confirm(SIGNUP, HASH, wrong(code))).isInstanceOf(InvalidVerificationCodeException.class);

        assertThat(store).doesNotContainKey("auth:verify:SIGNUP:ticket:" + HASH);
    }

    @Test
    @DisplayName("설정 값이 0 이하면 시작할 때 실패한다")
    void invalidProperties() {
        assertThatThrownBy(() -> new EmailVerificationProperties(Duration.ZERO, 5, Duration.ofSeconds(60), 5, Duration.ofHours(1)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new EmailVerificationProperties(Duration.ofMinutes(5), 0, Duration.ofSeconds(60), 5, Duration.ofHours(1)))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
