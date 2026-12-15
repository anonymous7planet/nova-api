package com.nova.anonymousplanet.notification.exception;

import com.nova.anonymousplanet.core.constant.DisplayTypeCode;
import com.nova.anonymousplanet.core.constant.error.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.notification.exception
 * fileName : NotificationErrorCode
 * author : Jinhong Min
 * date : 2026-02-27
 * description : 알림 서비스 에러 코드 (모듈: NOTIFICATION)
 * 코드 형식은 ErrorCode 참고: {모듈}-{HTTP 상태}-{순번 2자리}
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-02-27      Jinhong Min      최초 생성
 * 2026-12-08      Jinhong Min      코드 형식을 {모듈}-{HTTP 상태}-{순번}으로 변경, 기본 에러 코드 추가, logMessage 추가
 * ==============================================
 */
@Getter
@RequiredArgsConstructor
public enum NotificationErrorCode implements ErrorCode {

    // --- [400] 잘못된 요청 ---
    INVALID_RECIPIENT(HttpStatus.BAD_REQUEST, "NOTIFICATION-400-01",
            "수신자 정보가 올바르지 않습니다.",
            "수신자 정보 검증 실패",
            DisplayTypeCode.ALERT),
    MISSING_TEMPLATE_VARIABLE(HttpStatus.BAD_REQUEST, "NOTIFICATION-400-02",
            "알림 템플릿의 필수 값이 누락되었습니다.",
            "템플릿 필수 변수 누락 variables={}",
            DisplayTypeCode.LOG),
    UNSUPPORTED_CHANNEL(HttpStatus.BAD_REQUEST, "NOTIFICATION-400-03",
            "지원하지 않는 발송 방식입니다.",
            "지원하지 않는 발송 채널 channel={}",
            DisplayTypeCode.LOG),

    INVALID_TEMPLATE_PATH(HttpStatus.BAD_REQUEST, "NOTIFICATION-400-04",
            "알림 템플릿 이름이 올바르지 않습니다.",
            "템플릿 파일 위치 형식 오류 templatePath={}",
            DisplayTypeCode.LOG),

    // --- [404] 리소스 없음 ---
    TEMPLATE_NOT_FOUND(HttpStatus.NOT_FOUND, "NOTIFICATION-404-01",
            "알림 템플릿을 찾을 수 없습니다.",
            "알림 템플릿 조회 결과 없음 templateCode={}",
            DisplayTypeCode.LOG),
    NOTIFICATION_NOT_FOUND(HttpStatus.NOT_FOUND, "NOTIFICATION-404-02",
            "알림 정보를 찾을 수 없습니다.",
            "알림 조회 결과 없음",
            DisplayTypeCode.ALERT),
    ATTACHMENT_NOT_FOUND(HttpStatus.NOT_FOUND, "NOTIFICATION-404-03",
            "첨부 파일을 찾을 수 없습니다.",
            "첨부/인라인 파일 없음 fileName={}",
            DisplayTypeCode.LOG),

    // --- [413] 크기 초과 ---
    ATTACHMENT_TOO_LARGE(HttpStatus.CONTENT_TOO_LARGE, "NOTIFICATION-413-01",
            "첨부 파일 크기가 허용 범위를 초과했습니다.",
            "첨부 파일 크기 제한 초과 fileName={}",
            DisplayTypeCode.LOG),

    // --- [500] 발송 실패 ---
    EMAIL_SEND_FAILED(HttpStatus.INTERNAL_SERVER_ERROR, "NOTIFICATION-500-01",
            "이메일 발송에 실패했습니다.",
            "이메일 발송 실패 (SMTP)",
            DisplayTypeCode.LOG),
    PUSH_SEND_FAILED(HttpStatus.INTERNAL_SERVER_ERROR, "NOTIFICATION-500-02",
            "푸시 알림 발송에 실패했습니다.",
            "푸시 발송 실패",
            DisplayTypeCode.LOG),
    SMS_SEND_FAILED(HttpStatus.INTERNAL_SERVER_ERROR, "NOTIFICATION-500-03",
            "문자 발송에 실패했습니다.",
            "SMS 발송 실패",
            DisplayTypeCode.LOG),
    TEMPLATE_RENDER_FAILED(HttpStatus.INTERNAL_SERVER_ERROR, "NOTIFICATION-500-04",
            "알림 내용 생성에 실패했습니다.",
            "템플릿 렌더링 실패 templateCode={}",
            DisplayTypeCode.LOG),
    ;

    private final HttpStatus status;            // HTTP 응답 상태
    private final String code;                  // 전체 에러 코드 ({모듈}-{HTTP 상태}-{순번})
    private final String message;               // 사용자 노출 메시지 템플릿
    private final String logMessage;            // 개발자용 로그 메시지 템플릿 ({} 자리표시자)
    private final DisplayTypeCode displayType;  // UI 노출 전략

    @Override
    public String getName() {
        return this.name();
    }
}
