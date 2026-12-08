package com.nova.anonymousplanet.notification.exception;

import com.nova.anonymousplanet.core.constant.error.ErrorCodeVerifier;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * NotificationErrorCode 코드 규칙 검사 (형식·모듈 접두사·HTTP 상태 일치·중복·메시지 누락)
 */
class NotificationErrorCodeTest {

    @Test
    @DisplayName("NotificationErrorCode는 에러 코드 규칙을 지킨다")
    void followsErrorCodeConvention() {
        List<String> violations = ErrorCodeVerifier.verify(NotificationErrorCode.class, "NOTIFICATION");
        assertEquals(List.of(), violations, () -> String.join(System.lineSeparator(), violations));
    }
}
