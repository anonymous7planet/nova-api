package com.nova.anonymousplanet.core.constant.error;

import com.nova.anonymousplanet.core.constant.DisplayTypeCode;
import org.slf4j.helpers.MessageFormatter;
import org.springframework.http.HttpStatus;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.core.constant.error
 * fileName : ErrorCode
 * author : Jinhong Min
 * date : 2026-02-27
 * description :
 * [Project Nova: Error Code System]
 * 1. 코드 형식: {모듈}-{HTTP 상태}-{순번 2자리}  (예: AUTH-401-01)
 * - 모듈: 서비스 이름 (COMMON, GATEWAY, AUTH, USER, SYSTEM, NOTIFICATION)
 * - HTTP 상태: status 필드와 반드시 같은 값
 * - 순번: 모듈+상태 안에서 01부터 증가, 00은 범용 오류용으로 예약 (예: COMMON-400-00)
 * - 코드는 전사에서 유일해야 하며, 조립하지 않고 enum 상수에 완성된 문자열로 작성한다 (검색 용이)
 *
 * 2. 메시지 (자리표시자는 SLF4J 스타일 {} 사용)
 * - message: 사용자 노출용 메시지. 짧고 추상적으로, 내부 정보·개인정보를 넣지 않는다
 *   사용자 메시지에는 가급적 {}를 쓰지 않는다. messageArgs는 두 템플릿에 같은 순서로 들어가므로,
 *   꼭 필요하면 logMessage의 {} 순서와 맞춘다 (예: INVALID_ENUM_VALUE)
 * - logMessage: 개발자용 로그 메시지. 무엇이 실패했는지 기술적으로 작성한다
 * - 예외의 messageArgs(...)로 넘긴 값이 두 템플릿의 {}에 같은 순서로 치환된다
 * - 인자 개수가 맞지 않아도 예외가 나지 않는다 (남는 {}는 그대로, 넘치는 인자는 무시)
 * - 비밀번호·토큰 등 민감 정보는 로그 템플릿에도 넣지 않는다
 *
 * 3. 보안 가이드
 * - 500 계열은 내부 스택트레이스나 DB 구조가 message에 노출되지 않도록 추상화한다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-02-27      Jinhong Min      최초 생성
 * 2026-12-08      Jinhong Min      groupCode/getFullCode 제거, 코드 형식을 {모듈}-{HTTP 상태}-{순번}으로 통일, logMessage 추가
 * ==============================================
 */
public interface ErrorCode {

    HttpStatus getStatus();             // HTTP 응답 상태

    String getCode();                   // 전체 에러 코드 (예: AUTH-401-01), 전사 유일

    String getMessage();                // 사용자 노출용 메시지 템플릿

    String getLogMessage();             // 개발자용 로그 메시지 템플릿

    DisplayTypeCode getDisplayType();   // UI 노출 전략

    String getName();                   // enum 상수명 (로그용)

    /**
     * 다국어 메시지 파일에서 사용자 메시지를 찾을 때 쓰는 키 (예: error.AUTH-401-01)
     * 파일에 키가 없으면 {@link #getMessage()}(한국어 기본 메시지)를 쓴다.
     */
    default String getMessageKey() {
        return "error." + getCode();
    }

    /**
     * 사용자 메시지의 {}에 값을 치환하여 반환
     */
    default String formatMessage(Object... args) {
        return format(getMessage(), args);
    }

    /**
     * 로그 메시지의 {}에 값을 치환하여 반환
     */
    default String formatLogMessage(Object... args) {
        return format(getLogMessage(), args);
    }

    /**
     * SLF4J MessageFormatter 기반 치환 (인자 개수 불일치에도 예외 없음)
     */
    static String format(String template, Object... args) {
        if (template == null || args == null || args.length == 0) {
            return template;
        }
        return MessageFormatter.arrayFormat(template, args).getMessage();
    }
}
