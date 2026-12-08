package com.nova.anonymousplanet.core.exception;

import com.nova.anonymousplanet.core.constant.DisplayTypeCode;
import com.nova.anonymousplanet.core.constant.error.CommonErrorCode;
import com.nova.anonymousplanet.core.exception.category.BadRequestException;
import com.nova.anonymousplanet.core.exception.category.NotFoundException;
import com.nova.anonymousplanet.core.exception.category.ServerException;
import com.nova.anonymousplanet.core.exception.common.InvalidEnumCodeException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * NovaApplicationException 메시지 조립 / 로그 컨텍스트 / 상태 검증 동작 검사
 */
class NovaApplicationExceptionTest {

    @Test
    @DisplayName("기본 생성자는 카테고리의 일반 ErrorCode를 사용한다")
    void defaultConstructorUsesGenericCode() {
        assertEquals(CommonErrorCode.BAD_REQUEST, new BadRequestException().getErrorCode());
        assertEquals(CommonErrorCode.NOT_FOUND, new NotFoundException().getErrorCode());
        assertEquals(CommonErrorCode.INTERNAL_SERVER_ERROR, new ServerException().getErrorCode());
    }

    @Test
    @DisplayName("messageArgs는 사용자 메시지와 로그 메시지에 같은 순서로 들어간다")
    void messageArgsFillBothTemplates() {
        NovaApplicationException ex = new BadRequestException(CommonErrorCode.INVALID_ENUM_VALUE)
                .messageArgs("GenderCode", "X");

        assertEquals("필드의 값이 유효하지 않습니다.([GenderCode]에 코드 [X]가 존재하지 않습니다.)", ex.getUserMessage());
        assertEquals("Enum 변환 실패 type=GenderCode code=X", ex.getLogMessage());
        assertEquals("[COMMON-400-05] Enum 변환 실패 type=GenderCode code=X", ex.getMessage());
        assertEquals(DisplayTypeCode.LOG, ex.getDisplayType());
    }

    @Test
    @DisplayName("인자가 모자라도 예외 없이 남은 자리표시자를 그대로 둔다")
    void missingArgsDoNotThrow() {
        NovaApplicationException ex = new BadRequestException(CommonErrorCode.TYPE_MISMATCH).messageArgs("age");

        assertEquals("요청 값 타입 변환 실패 name=age value={}", ex.getLogMessage());
        assertEquals(CommonErrorCode.TYPE_MISMATCH.getMessage(), ex.getUserMessage());
    }

    @Test
    @DisplayName("userMessage를 지정하면 ErrorCode의 사용자 메시지 대신 사용한다")
    void userMessageOverridesTemplate() {
        NovaApplicationException ex = new BadRequestException(CommonErrorCode.INVALID_PARAMETER)
                .messageArgs("nickname")
                .userMessage("닉네임 {}은(는) 사용할 수 없습니다.");

        assertEquals("닉네임 nickname은(는) 사용할 수 없습니다.", ex.getUserMessage());
    }

    @Test
    @DisplayName("logContext는 입력 순서를 유지하고 외부에서 수정할 수 없다")
    void logContextKeepsOrderAndIsReadOnly() {
        NovaApplicationException ex = new NotFoundException()
                .logContext("userId", 10L)
                .logContext("reason", "탈퇴 회원");

        Map<String, Object> context = ex.getLogContext();
        assertEquals("[userId, reason]", context.keySet().toString());
        assertThrows(UnsupportedOperationException.class, () -> context.put("x", 1));
    }

    @Test
    @DisplayName("getMessageArgs는 복사본을 반환한다")
    void messageArgsAreCopied() {
        NovaApplicationException ex = new BadRequestException().messageArgs("a");
        ex.getMessageArgs()[0] = "changed";

        assertEquals("a", ex.getMessageArgs()[0]);
    }

    @Test
    @DisplayName("원인 예외를 보존한다")
    void keepsCause() {
        IllegalStateException cause = new IllegalStateException("db down");
        ServerException ex = new ServerException(CommonErrorCode.DATABASE_ERROR, cause);

        assertSame(cause, ex.getCause());
    }

    @Test
    @DisplayName("카테고리와 맞지 않는 ErrorCode도 예외를 던지지 않고 응답 상태는 ErrorCode를 따른다")
    void statusMismatchOnlyWarns() {
        NotFoundException ex = assertDoesNotThrow(() -> new NotFoundException(CommonErrorCode.CONFLICT));

        assertEquals(HttpStatus.CONFLICT, ex.getErrorCode().getStatus());
    }

    @Test
    @DisplayName("상세 예외는 정의된 ErrorCode와 인자를 채운다")
    void detailedExceptionFillsArgs() {
        InvalidEnumCodeException ex = new InvalidEnumCodeException(DisplayTypeCode.class, "BAD");

        assertEquals(CommonErrorCode.INVALID_ENUM_VALUE, ex.getErrorCode());
        assertEquals("Enum 변환 실패 type=DisplayTypeCode code=BAD", ex.getLogMessage());
    }
}
