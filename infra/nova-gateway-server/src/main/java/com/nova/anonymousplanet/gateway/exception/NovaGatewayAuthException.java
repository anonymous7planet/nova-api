package com.nova.anonymousplanet.gateway.exception;

import com.nova.anonymousplanet.core.constant.error.ErrorCode;
import org.springframework.security.core.AuthenticationException;



/**
 * Gateway(Spring Security) 인증 실패 예외
 * - Spring Security 흐름에서 처리되도록 AuthenticationException을 상속한다 (NovaApplicationException 계층과 별도)
 * - 사용자 메시지는 ErrorCode.message, 로그 메시지는 ErrorCode.logMessage + detail
 */

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.gateway.exception
 * fileName : NovaGatewayAuthException
 * author : Jinhong Min
 * date : 2025-11-15
 * description :
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2025-11-15      Jinhong Min      최초 생성
 * 2026-12-08      Jinhong Min      customMessage 제거, 로그 메시지는 ErrorCode.logMessage + detail 규칙으로 통일
 * ==============================================
 */
public class NovaGatewayAuthException extends AuthenticationException {

    private final transient ErrorCode errorCode;
    private final String detail;    // 로그용 상세 내용 (선택)

    public NovaGatewayAuthException(ErrorCode errorCode) {
        this(errorCode, null);
    }

    public NovaGatewayAuthException(ErrorCode errorCode, String detail) {
        super("[" + errorCode.getCode() + "] " + errorCode.getLogMessage() + (detail != null ? " - " + detail : ""));
        this.errorCode = errorCode;
        this.detail = detail;
    }

    public ErrorCode getErrorCode() {
        return errorCode;
    }

    public String getDetail() {
        return detail;
    }
}
