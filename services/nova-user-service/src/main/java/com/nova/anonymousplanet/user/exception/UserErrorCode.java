package com.nova.anonymousplanet.user.exception;

import com.nova.anonymousplanet.core.constant.DisplayTypeCode;
import com.nova.anonymousplanet.core.constant.error.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.user.exception
 * fileName : UserErrorCode
 * author : Jinhong Min
 * date : 2026-02-27
 * description : 회원 서비스 에러 코드 (모듈: USER)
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
public enum UserErrorCode implements ErrorCode {

    // --- [400] 잘못된 요청 ---
    INVALID_PROFILE_IMAGE(HttpStatus.BAD_REQUEST, "USER-400-01",
            "지원하지 않는 이미지 형식입니다.",
            "지원하지 않는 이미지 형식 contentType={}",
            DisplayTypeCode.ALERT),
    PROFILE_IMAGE_LIMIT_EXCEEDED(HttpStatus.BAD_REQUEST, "USER-400-02",
            "등록 가능한 프로필 이미지 수를 초과했습니다.",
            "프로필 이미지 최대 개수 초과 max={}",
            DisplayTypeCode.ALERT),
    INVALID_IDEAL_CONDITION(HttpStatus.BAD_REQUEST, "USER-400-03",
            "이상형 조건이 올바르지 않습니다.",
            "이상형 조건 검증 실패",
            DisplayTypeCode.ALERT),
    SELF_REQUEST_NOT_ALLOWED(HttpStatus.BAD_REQUEST, "USER-400-04",
            "자기 자신에게는 요청할 수 없습니다.",
            "자기 자신을 대상으로 한 요청",
            DisplayTypeCode.ALERT),

    // --- [403] 접근 제한 ---
    BLOCKED_USER(HttpStatus.FORBIDDEN, "USER-403-01",
            "차단된 회원입니다.",
            "차단 관계 회원 간 접근",
            DisplayTypeCode.ALERT),
    PROFILE_ACCESS_DENIED(HttpStatus.FORBIDDEN, "USER-403-02",
            "비공개 프로필입니다.",
            "비공개 프로필 접근",
            DisplayTypeCode.ALERT),

    // --- [404] 리소스 없음 ---
    USER_NOT_FOUND(HttpStatus.NOT_FOUND, "USER-404-01",
            "존재하지 않는 회원입니다.",
            "회원 조회 결과 없음",
            DisplayTypeCode.ALERT),
    PROFILE_NOT_FOUND(HttpStatus.NOT_FOUND, "USER-404-02",
            "프로필 정보를 찾을 수 없습니다.",
            "프로필 조회 결과 없음",
            DisplayTypeCode.ALERT),
    PROFILE_IMAGE_NOT_FOUND(HttpStatus.NOT_FOUND, "USER-404-03",
            "프로필 이미지를 찾을 수 없습니다.",
            "프로필 이미지 조회 결과 없음",
            DisplayTypeCode.ALERT),

    // --- [409] 중복·상태 충돌 ---
    NICKNAME_ALREADY_EXISTS(HttpStatus.CONFLICT, "USER-409-01",
            "이미 사용 중인 닉네임입니다.",
            "닉네임 중복",
            DisplayTypeCode.ALERT),
    ALREADY_BLOCKED(HttpStatus.CONFLICT, "USER-409-02",
            "이미 차단한 회원입니다.",
            "이미 차단한 회원 재차단 시도",
            DisplayTypeCode.TOAST),

    // --- [410] 탈퇴 ---
    USER_WITHDRAWN(HttpStatus.GONE, "USER-410-01",
            "탈퇴한 회원입니다.",
            "탈퇴 회원 조회",
            DisplayTypeCode.ALERT),

    // --- [500] 내부 장애 ---
    PROFILE_IMAGE_UPLOAD_FAILED(HttpStatus.INTERNAL_SERVER_ERROR, "USER-500-01",
            "프로필 이미지 업로드에 실패했습니다.",
            "프로필 이미지 저장소 업로드 실패",
            DisplayTypeCode.ALERT),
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
