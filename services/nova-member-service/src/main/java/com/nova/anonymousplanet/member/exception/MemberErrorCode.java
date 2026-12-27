package com.nova.anonymousplanet.member.exception;

import com.nova.anonymousplanet.core.constant.DisplayTypeCode;
import com.nova.anonymousplanet.core.constant.error.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.exception
 * fileName : MemberErrorCode
 * author : Jinhong Min
 * date : 2026-12-27
 * description : 회원 서비스 에러 코드 (모듈: MEMBER)
 * 코드 형식은 ErrorCode 참고: {모듈}-{HTTP 상태}-{순번 2자리}
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-27      Jinhong Min      최초 생성
 * ==============================================
 */
@Getter
@RequiredArgsConstructor
public enum MemberErrorCode implements ErrorCode {

    // --- [404] 리소스 없음 ---
    MEMBER_NOT_FOUND(HttpStatus.NOT_FOUND, "MEMBER-404-01",
            "존재하지 않는 회원입니다.",
            "회원 조회 결과 없음",
            DisplayTypeCode.ALERT);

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
