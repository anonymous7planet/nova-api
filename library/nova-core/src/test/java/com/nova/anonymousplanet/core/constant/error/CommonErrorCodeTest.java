package com.nova.anonymousplanet.core.constant.error;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * CommonErrorCode 코드 규칙 검사 (형식·모듈 접두사·HTTP 상태 일치·중복·메시지 누락)
 */
class CommonErrorCodeTest {

    @Test
    @DisplayName("CommonErrorCode는 에러 코드 규칙을 지킨다")
    void followsErrorCodeConvention() {
        List<String> violations = ErrorCodeVerifier.verify(CommonErrorCode.class, "COMMON");
        assertEquals(List.of(), violations, () -> String.join(System.lineSeparator(), violations));
    }
}
