package com.nova.anonymousplanet.core.constant.error;

import com.nova.anonymousplanet.core.constant.DisplayTypeCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * ErrorCodeVerifier가 규칙 위반을 실제로 잡아내는지 검사
 */
class ErrorCodeVerifierTest {

    /** 규칙을 일부러 어긴 테스트용 ErrorCode */
    enum BrokenErrorCode implements ErrorCode {
        OK(HttpStatus.NOT_FOUND, "TEST-404-01", "찾을 수 없습니다.", "조회 실패 id={}"),
        WRONG_FORMAT(HttpStatus.BAD_REQUEST, "TEST-400-1", "잘못된 요청", "잘못된 요청"),
        WRONG_PREFIX(HttpStatus.BAD_REQUEST, "AUTH-400-01", "잘못된 요청", "잘못된 요청"),
        STATUS_MISMATCH(HttpStatus.CONFLICT, "TEST-400-02", "충돌", "충돌"),
        DUPLICATED(HttpStatus.NOT_FOUND, "TEST-404-01", "중복", "중복"),
        BLANK_LOG(HttpStatus.BAD_REQUEST, "TEST-400-03", "잘못된 요청", " "),
        TOO_MANY_USER_ARGS(HttpStatus.BAD_REQUEST, "TEST-400-04", "{}와 {}", "값={}");

        private final HttpStatus status;
        private final String code;
        private final String message;
        private final String logMessage;

        BrokenErrorCode(HttpStatus status, String code, String message, String logMessage) {
            this.status = status;
            this.code = code;
            this.message = message;
            this.logMessage = logMessage;
        }

        @Override public HttpStatus getStatus() { return status; }
        @Override public String getCode() { return code; }
        @Override public String getMessage() { return message; }
        @Override public String getLogMessage() { return logMessage; }
        @Override public DisplayTypeCode getDisplayType() { return DisplayTypeCode.ALERT; }
        @Override public String getName() { return name(); }
    }

    @Test
    @DisplayName("규칙을 어긴 항목마다 위반 내용을 반환한다")
    void detectsViolations() {
        List<String> violations = ErrorCodeVerifier.verify(BrokenErrorCode.class, "TEST");

        assertEquals(6, violations.size(), () -> String.join("\n", violations));
        assertTrue(has(violations, "WRONG_FORMAT", "코드 형식 오류"));
        assertTrue(has(violations, "WRONG_PREFIX", "모듈 접두사 불일치"));
        assertTrue(has(violations, "STATUS_MISMATCH", "HTTP 상태와 status 불일치"));
        assertTrue(has(violations, "DUPLICATED", "코드 중복"));
        assertTrue(has(violations, "BLANK_LOG", "logMessage가 비어 있음"));
        assertTrue(has(violations, "TOO_MANY_USER_ARGS", "사용자 메시지의 {} 개수"));
    }

    private boolean has(List<String> violations, String name, String keyword) {
        return violations.stream().anyMatch(v -> v.contains("." + name + ":") && v.contains(keyword));
    }
}
