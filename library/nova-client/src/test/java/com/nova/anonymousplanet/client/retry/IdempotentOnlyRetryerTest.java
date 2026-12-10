package com.nova.anonymousplanet.client.retry;

import feign.Request;
import feign.Request.HttpMethod;
import feign.RetryableException;
import feign.Retryer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.client.retry
 * fileName : IdempotentOnlyRetryerTest
 * author : Jinhong Min
 * date : 2026-12-10
 * description :
 * 조회 요청만 재시도하는지 검증
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-10      Jinhong Min      최초 생성
 * ==============================================
 */
class IdempotentOnlyRetryerTest {

    @ParameterizedTest
    @EnumSource(value = HttpMethod.class, names = {"POST", "PUT", "PATCH", "DELETE"})
    @DisplayName("저장·변경 요청은 한 번도 재시도하지 않고 바로 실패한다")
    void nonIdempotentIsNotRetried(HttpMethod method) {
        Retryer retryer = new IdempotentOnlyRetryer(1, 1, 3);
        RetryableException e = retryable(method);

        RetryableException thrown = assertThrows(RetryableException.class, () -> retryer.continueOrPropagate(e));
        assertSame(e, thrown);
    }

    @ParameterizedTest
    @EnumSource(value = HttpMethod.class, names = {"GET", "HEAD", "OPTIONS"})
    @DisplayName("조회 요청은 총 시도 횟수(maxAttempts)에 도달할 때까지 재시도한다")
    void idempotentIsRetriedUntilMaxAttempts(HttpMethod method) {
        Retryer retryer = new IdempotentOnlyRetryer(1, 1, 3);
        RetryableException e = retryable(method);

        // 첫 시도 실패 후 2번 재시도 허용 (총 3번 시도)
        assertDoesNotThrow(() -> retryer.continueOrPropagate(e));
        assertDoesNotThrow(() -> retryer.continueOrPropagate(e));
        assertThrows(RetryableException.class, () -> retryer.continueOrPropagate(e));
    }

    @Test
    @DisplayName("요청 메서드를 알 수 없으면 재시도하지 않는다")
    void unknownMethodIsNotRetried() {
        Retryer retryer = new IdempotentOnlyRetryer(1, 1, 3);
        RetryableException e = new RetryableException(-1, "connection refused", null, (Long) null, request(HttpMethod.GET));

        assertThrows(RetryableException.class, () -> retryer.continueOrPropagate(e));
    }

    @Test
    @DisplayName("clone()은 시도 횟수가 초기화된 새 인스턴스를 돌려준다")
    void cloneResetsAttempts() {
        Retryer retryer = new IdempotentOnlyRetryer(1, 1, 2);
        RetryableException e = retryable(HttpMethod.GET);

        assertDoesNotThrow(() -> retryer.continueOrPropagate(e));
        assertThrows(RetryableException.class, () -> retryer.continueOrPropagate(e));

        Retryer cloned = retryer.clone();
        assertNotSame(retryer, cloned);
        assertDoesNotThrow(() -> cloned.continueOrPropagate(e));
    }

    private RetryableException retryable(HttpMethod method) {
        return new RetryableException(-1, "connection refused", method, (Long) null, request(method));
    }

    private Request request(HttpMethod method) {
        return Request.create(method, "http://nova-user-service/v1/users/1", Map.of(), null, StandardCharsets.UTF_8, null);
    }
}
