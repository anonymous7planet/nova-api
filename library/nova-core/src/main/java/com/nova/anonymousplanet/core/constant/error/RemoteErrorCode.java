package com.nova.anonymousplanet.core.constant.error;

import com.nova.anonymousplanet.core.constant.DisplayTypeCode;
import org.springframework.http.HttpStatus;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.core.constant.error
 * fileName : RemoteErrorCode
 * author : Jinhong Min
 * date : 2026-12-08
 * description :
 * 다른 서비스(Feign 호출 대상)가 응답한 에러 정보를 담는 ErrorCode 구현체
 * - 원격 서비스의 코드/메시지/상태를 그대로 보존하여 호출자 응답에도 동일하게 전달한다
 * - enum이 아니므로 코드 유일성 검사 대상이 아니다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-08      Jinhong Min      최초 생성
 * ==============================================
 */
public record RemoteErrorCode(
        HttpStatus status,              // 원격 서비스 응답 HTTP 상태
        String code,                    // 원격 서비스 에러 코드 (예: AUTH-404-01)
        String message,                 // 원격 서비스 사용자 메시지
        DisplayTypeCode displayType     // 원격 서비스 UI 노출 전략
) implements ErrorCode {

    private static final String LOG_MESSAGE = "원격 서비스 오류 응답 method={}";

    @Override
    public HttpStatus getStatus() {
        return status;
    }

    @Override
    public String getCode() {
        return code;
    }

    @Override
    public String getMessage() {
        return message;
    }

    @Override
    public String getLogMessage() {
        return LOG_MESSAGE;
    }

    @Override
    public DisplayTypeCode getDisplayType() {
        return displayType;
    }

    @Override
    public String getName() {
        return "REMOTE_ERROR";
    }
}
