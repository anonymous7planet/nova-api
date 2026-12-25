package com.nova.anonymousplanet.auth.exception;

import com.nova.anonymousplanet.core.constant.DisplayTypeCode;
import com.nova.anonymousplanet.core.constant.error.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.exception
 * fileName : AuthErrorCode
 * author : Jinhong Min
 * date : 2026-02-27
 * description : 인증 서비스 에러 코드 (모듈: AUTH)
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
public enum AuthErrorCode implements ErrorCode {

    // --- [400] 잘못된 요청 ---
    REGISTER_FAILED(HttpStatus.BAD_REQUEST, "AUTH-400-01",
            "회원 가입 중 문제가 발생했습니다.",
            "회원 가입 처리 실패",
            DisplayTypeCode.ALERT),
    PASSWORD_MISMATCH(HttpStatus.BAD_REQUEST, "AUTH-400-02",
            "비밀번호를 동일하게 입력해주세요.",
            "비밀번호 확인 값 불일치",
            DisplayTypeCode.ALERT),
    LOGIN_FAILED(HttpStatus.BAD_REQUEST, "AUTH-400-03",
            "아이디 또는 비밀번호가 올바르지 않습니다.",
            "로그인 실패 (계정 없음 또는 비밀번호 불일치)",
            DisplayTypeCode.ALERT),
    VERIFICATION_CODE_INVALID(HttpStatus.BAD_REQUEST, "AUTH-400-04",
            "인증번호가 올바르지 않습니다.",
            "인증번호 불일치",
            DisplayTypeCode.ALERT),
    VERIFICATION_CODE_EXPIRED(HttpStatus.BAD_REQUEST, "AUTH-400-05",
            "인증번호가 만료되었습니다. 다시 요청해주세요.",
            "인증번호 유효시간 만료",
            DisplayTypeCode.ALERT),
    CURRENT_PASSWORD_MISMATCH(HttpStatus.BAD_REQUEST, "AUTH-400-06",
            "현재 비밀번호가 일치하지 않습니다.",
            "현재 비밀번호 검증 실패",
            DisplayTypeCode.ALERT),
    SAME_AS_OLD_PASSWORD(HttpStatus.BAD_REQUEST, "AUTH-400-07",
            "기존과 다른 비밀번호를 입력해주세요.",
            "새 비밀번호가 기존 비밀번호와 동일",
            DisplayTypeCode.ALERT),
    PROFILE_IMAGE_COUNT(HttpStatus.BAD_REQUEST, "AUTH-400-08",
            "프로필 사진은 3~5장을 올려주세요.",
            "프로필 사진 개수 오류",
            DisplayTypeCode.ALERT),
    PROFILE_IMAGE_INVALID(HttpStatus.BAD_REQUEST, "AUTH-400-09",
            "JPEG 또는 PNG 사진만 올릴 수 있습니다.",
            "프로필 사진 형식 오류 (JPEG·PNG 아님, 깨진 파일, 너무 큰 그림)",
            DisplayTypeCode.ALERT),
    EMAIL_NOT_VERIFIED(HttpStatus.BAD_REQUEST, "AUTH-400-10",
            "이메일 인증을 먼저 완료해주세요.",
            "가입 이메일 인증 확인증이 없거나 만료됨, 다른 이메일의 확인증",
            DisplayTypeCode.ALERT),
    ACTIVITY_EXPORT_TOO_LARGE(HttpStatus.BAD_REQUEST, "AUTH-400-11",
            "한 번에 10,000건까지 받을 수 있습니다. 기간을 줄여주세요.",
            "관리자 활동 기록 다운로드 건수 초과",
            DisplayTypeCode.ALERT),
    REPORT_DESCRIPTION_REQUIRED(HttpStatus.BAD_REQUEST, "AUTH-400-12",
            "신고 내용을 입력해 주세요.",
            "기타 사유 신고에 내용 없음",
            DisplayTypeCode.ALERT),
    SELF_REPORT(HttpStatus.BAD_REQUEST, "AUTH-400-13",
            "본인은 신고할 수 없습니다.",
            "본인 신고 시도",
            DisplayTypeCode.ALERT),
    SELF_BLOCK(HttpStatus.BAD_REQUEST, "AUTH-400-14",
            "본인은 차단할 수 없습니다.",
            "본인 차단 시도",
            DisplayTypeCode.ALERT),
    REPORT_FILE_COUNT(HttpStatus.BAD_REQUEST, "AUTH-400-15",
            "증거 파일을 1~5개 첨부해 주세요.",
            "신고 첨부 파일 개수 오류",
            DisplayTypeCode.ALERT),
    REPORT_FILE_INVALID(HttpStatus.BAD_REQUEST, "AUTH-400-16",
            "첨부할 수 없는 파일입니다. 이미지, 음성, 영상, PDF, TXT 파일만 올릴 수 있습니다.",
            "신고 첨부 파일 형식 오류 (허용하지 않는 확장자, 빈 파일, 이미지가 아닌 이미지 파일)",
            DisplayTypeCode.ALERT),
    REPORT_VIOLATION_REQUIRED(HttpStatus.BAD_REQUEST, "AUTH-400-17",
            "위반 항목을 선택해 주세요.",
            "위반 항목 없는 신고 검토",
            DisplayTypeCode.ALERT),
    REPORT_POINTS_REQUIRED(HttpStatus.BAD_REQUEST, "AUTH-400-18",
            "기타 위반은 점수(1~3점)를 선택해 주세요.",
            "점수 없는 기타 위반 검토",
            DisplayTypeCode.ALERT),
    SAME_INCIDENT_INVALID(HttpStatus.BAD_REQUEST, "AUTH-400-19",
            "같은 회원의 확정된 신고만 같은 사건으로 묶을 수 있습니다.",
            "같은 사건 신고 번호 오류",
            DisplayTypeCode.ALERT),

    // --- [401] 토큰 인증 ---
    TOKEN_INVALID(HttpStatus.UNAUTHORIZED, "AUTH-401-01",
            "유효하지 않은 인증 토큰입니다.",
            "토큰 검증 실패",
            DisplayTypeCode.ALERT),
    TOKEN_NOT_FOUND(HttpStatus.UNAUTHORIZED, "AUTH-401-02",
            "인증 토큰이 존재하지 않습니다.",
            "토큰 없음",
            DisplayTypeCode.ALERT),
    TOKEN_EXPIRED(HttpStatus.UNAUTHORIZED, "AUTH-401-03",
            "인증 세션이 만료되었습니다. 다시 로그인해주세요.",
            "토큰 만료",
            DisplayTypeCode.ALERT),
    REFRESH_TOKEN_INVALID(HttpStatus.UNAUTHORIZED, "AUTH-401-04",
            "로그인 정보가 유효하지 않습니다. 다시 로그인해주세요.",
            "리프레시 토큰 불일치 또는 위변조",
            DisplayTypeCode.ALERT),
    REFRESH_TOKEN_NOT_FOUND(HttpStatus.UNAUTHORIZED, "AUTH-401-05",
            "로그인 정보가 만료되었습니다. 다시 로그인해주세요.",
            "Redis에 리프레시 토큰 없음 (만료 또는 로그아웃)",
            DisplayTypeCode.ALERT),
    DEVICE_MISMATCH(HttpStatus.UNAUTHORIZED, "AUTH-401-06",
            "다른 기기에서 발급된 인증 정보입니다. 다시 로그인해주세요.",
            "토큰 발급 기기와 요청 기기 불일치",
            DisplayTypeCode.ALERT),

    // --- [403] 접근 제한 ---
    REJOIN_RESTRICTED(HttpStatus.FORBIDDEN, "AUTH-403-01",
            "탈퇴한 계정의 정보로는 정해진 기간 동안 다시 가입할 수 없습니다.",
            "탈퇴 후 재가입 제한 기간 내 가입 시도",
            DisplayTypeCode.ALERT),
    USER_INACTIVE(HttpStatus.FORBIDDEN, "AUTH-403-02",
            "비활성화된 회원입니다.",
            "로그인 불가 상태 회원의 접근",
            DisplayTypeCode.ALERT),
    INVALID_GATEWAY_ACCESS(HttpStatus.FORBIDDEN, "AUTH-403-03",
            "비정상적인 접근이 감지되었습니다.",
            "Gateway를 거치지 않은 비정상 접근",
            DisplayTypeCode.ALERT),
    USER_SUSPENDED(HttpStatus.FORBIDDEN, "AUTH-403-04",
            "이용이 정지된 회원입니다.",
            "정지 회원의 로그인/재발급 시도",
            DisplayTypeCode.ALERT),
    PASSWORD_CHANGE_REQUIRED(HttpStatus.FORBIDDEN, "AUTH-403-05",
            "새 비밀번호를 정해야 로그인할 수 있습니다.",
            "초기 비밀번호를 바꾸지 않은 관리자의 로그인",
            DisplayTypeCode.ALERT),
    USER_SUSPENDED_UNTIL(HttpStatus.FORBIDDEN, "AUTH-403-06",
            "{}까지 이용이 정지된 회원입니다. 사유: {}",
            "기간 정지 회원의 로그인 시도 until={}, reason={}",
            DisplayTypeCode.ALERT),
    REPORT_SAME_REVIEWER(HttpStatus.FORBIDDEN, "AUTH-403-07",
            "1차 검토한 사람은 2차 확인을 할 수 없습니다.",
            "1차 검토자의 2차 확인 시도",
            DisplayTypeCode.ALERT),

    // --- [404] 리소스 없음 ---
    USER_NOT_FOUND(HttpStatus.NOT_FOUND, "AUTH-404-01",
            "존재하지 않는 회원입니다.",
            "회원 조회 결과 없음",
            DisplayTypeCode.ALERT),
    PROFILE_IMAGE_NOT_FOUND(HttpStatus.NOT_FOUND, "AUTH-404-02",
            "사용자의 프로필 이미지를 찾을 수 없습니다.",
            "프로필 이미지 조회 결과 없음",
            DisplayTypeCode.ALERT),
    REPORT_NOT_FOUND(HttpStatus.NOT_FOUND, "AUTH-404-03",
            "존재하지 않는 신고입니다.",
            "신고 조회 결과 없음 reportId={}",
            DisplayTypeCode.ALERT),
    REPORT_FILE_NOT_FOUND(HttpStatus.NOT_FOUND, "AUTH-404-04",
            "존재하지 않는 파일입니다.",
            "신고 첨부 파일 조회 결과 없음 fileId={}",
            DisplayTypeCode.ALERT),
    SANCTION_NOT_FOUND(HttpStatus.NOT_FOUND, "AUTH-404-05",
            "존재하지 않는 제재입니다.",
            "제재 조회 결과 없음 sanctionId={}",
            DisplayTypeCode.ALERT),
    FRIEND_REQUEST_NOT_FOUND(HttpStatus.NOT_FOUND, "AUTH-404-06",
            "존재하지 않는 친구 요청입니다.",
            "친구 요청 조회 결과 없음 (남의 요청 포함) requestId={}",
            DisplayTypeCode.ALERT),

    // --- [409] 중복 ---
    EMAIL_ALREADY_EXISTS(HttpStatus.CONFLICT, "AUTH-409-01",
            "이미 사용 중인 이메일입니다.",
            "이메일 중복",
            DisplayTypeCode.ALERT),
    PHONE_ALREADY_EXISTS(HttpStatus.CONFLICT, "AUTH-409-02",
            "이미 가입된 휴대폰 번호입니다.",
            "휴대폰 번호 중복",
            DisplayTypeCode.ALERT),
    NICKNAME_ALREADY_EXISTS(HttpStatus.CONFLICT, "AUTH-409-03",
            "이미 사용 중인 닉네임입니다.",
            "닉네임 중복",
            DisplayTypeCode.ALERT),
    LAST_ADMIN_WITHDRAW(HttpStatus.CONFLICT, "AUTH-409-04",
            "마지막 남은 최고관리자입니다. 다른 최고관리자를 먼저 만들어 주세요.",
            "최고관리자가 0명이 되는 탈퇴·삭제·사용 중지·권한 변경 시도",
            DisplayTypeCode.ALERT),
    SIGNUP_QUOTA_FULL(HttpStatus.CONFLICT, "AUTH-409-05",
            "가입 정원이 모두 찼습니다. 다음 모집을 기다려주세요.",
            "성별 가입 정원 초과",
            DisplayTypeCode.ALERT),
    SIGNUP_DAILY_LIMIT_EXCEEDED(HttpStatus.CONFLICT, "AUTH-409-06",
            "오늘 가입할 수 있는 인원이 모두 찼습니다. 내일 다시 시도해주세요.",
            "하루 가입자 수 초과",
            DisplayTypeCode.ALERT),
    DUPLICATE_LOGIN_ID(HttpStatus.CONFLICT, "AUTH-409-07",
            "이미 사용 중인 아이디입니다.",
            "관리자 아이디 중복",
            DisplayTypeCode.ALERT),
    ADMIN_ACCOUNT_LIMIT_EXCEEDED(HttpStatus.CONFLICT, "AUTH-409-08",
            "이 권한의 관리자 인원이 가득 찼습니다.",
            "관리자 권한별 인원 제한 초과",
            DisplayTypeCode.ALERT),
    REPORT_ALREADY_RECEIVED(HttpStatus.CONFLICT, "AUTH-409-09",
            "이미 신고한 회원입니다. 처리가 끝난 뒤 다시 신고할 수 있습니다.",
            "처리 전 중복 신고",
            DisplayTypeCode.ALERT),
    REPORT_ALREADY_HANDLED(HttpStatus.CONFLICT, "AUTH-409-10",
            "이미 처리한 신고입니다.",
            "처리한 신고를 다시 처리 시도",
            DisplayTypeCode.ALERT),
    REPORT_NOT_REVIEWED(HttpStatus.CONFLICT, "AUTH-409-11",
            "아직 1차 검토를 하지 않은 신고입니다.",
            "1차 검토 전 신고의 2차 확인 시도",
            DisplayTypeCode.ALERT),
    SANCTION_NOT_CHANGEABLE(HttpStatus.CONFLICT, "AUTH-409-12",
            "이미 취소했거나 결정할 수 없는 제재입니다.",
            "바꿀 수 없는 제재의 취소·결정 시도",
            DisplayTypeCode.ALERT),
    FRIEND_REQUEST_ALREADY_SENT(HttpStatus.CONFLICT, "AUTH-409-13",
            "이미 친구 요청을 보냈거나 친구였던 회원입니다.",
            "같은 회원에게 다시 친구 요청 시도",
            DisplayTypeCode.ALERT),
    FRIEND_REQUEST_CLOSED(HttpStatus.CONFLICT, "AUTH-409-14",
            "이미 끝난 친구 요청입니다.",
            "답했거나 취소했거나 기간이 지난 친구 요청의 처리 시도",
            DisplayTypeCode.ALERT),

    // --- [410] 탈퇴 ---
    USER_WITHDRAWN(HttpStatus.GONE, "AUTH-410-01",
            "이미 탈퇴한 회원입니다.",
            "탈퇴 회원의 접근",
            DisplayTypeCode.ALERT),

    // --- [423] 계정 잠금 ---
    ACCOUNT_LOCKED(HttpStatus.LOCKED, "AUTH-423-01",
            "로그인 시도 횟수를 초과하여 계정이 잠겼습니다.",
            "로그인 실패 횟수 초과로 계정 잠금",
            DisplayTypeCode.ALERT),

    // --- [429] 요청 제한 ---
    VERIFICATION_REQUEST_LIMIT_EXCEEDED(HttpStatus.TOO_MANY_REQUESTS, "AUTH-429-01",
            "인증번호 요청 횟수를 초과했습니다. 잠시 후 다시 시도해주세요.",
            "인증번호 요청 횟수 제한 초과",
            DisplayTypeCode.TOAST),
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
