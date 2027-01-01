package com.nova.anonymousplanet.system.exception;

import com.nova.anonymousplanet.core.constant.DisplayTypeCode;
import com.nova.anonymousplanet.core.constant.error.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.system.exception
 * fileName : SystemErrorCode
 * author : Jinhong Min
 * date : 2026-02-27
 * description : 시스템(공통코드) 서비스 에러 코드 (모듈: SYSTEM)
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
public enum SystemErrorCode implements ErrorCode {

    // --- [400] 잘못된 요청 ---
    UNSUPPORTED_LANGUAGE(HttpStatus.BAD_REQUEST, "SYSTEM-400-01",
            "지원하지 않는 언어입니다.",
            "지원하지 않는 언어 코드 lang={}",
            DisplayTypeCode.LOG),
    INVALID_PARENT_CODE(HttpStatus.BAD_REQUEST, "SYSTEM-400-02",
            "상위 코드가 올바르지 않습니다.",
            "상위 코드 검증 실패 parentCode={}",
            DisplayTypeCode.ALERT),
    INVALID_DISPLAY_PERIOD(HttpStatus.BAD_REQUEST, "SYSTEM-400-03",
            "종료 일시는 시작 일시보다 늦어야 합니다.",
            "팝업·배너 기간 오류 startAt={}, endAt={}",
            DisplayTypeCode.ALERT),
    DISPLAY_CONTENT_REQUIRED(HttpStatus.BAD_REQUEST, "SYSTEM-400-04",
            "팝업은 한국어와 영어 본문을 입력해 주세요.",
            "팝업 본문 없음 shape={}",
            DisplayTypeCode.ALERT),
    DISPLAY_TYPE_FIXED(HttpStatus.BAD_REQUEST, "SYSTEM-400-06",
            "종류는 바꿀 수 없습니다.",
            "팝업·배너 종류 변경 시도",
            DisplayTypeCode.ALERT),
    DISPLAY_IMAGE_INVALID(HttpStatus.BAD_REQUEST, "SYSTEM-400-07",
            "이미지는 2MB 이하의 JPG·PNG 만 올릴 수 있습니다.",
            "팝업·배너 이미지 형식·크기 오류",
            DisplayTypeCode.ALERT),
    DISPLAY_NOT_IMAGE_TYPE(HttpStatus.BAD_REQUEST, "SYSTEM-400-08",
            "이미지 종류의 팝업·배너가 아닙니다.",
            "글 종류에 이미지 올리기·지우기 시도",
            DisplayTypeCode.ALERT),
    DISPLAY_IMAGE_REQUIRED(HttpStatus.BAD_REQUEST, "SYSTEM-400-09",
            "한국어 이미지를 먼저 올려 주세요.",
            "한국어 이미지 없이 켜거나 한국어 이미지를 지움",
            DisplayTypeCode.ALERT),
    DISPLAY_BUTTON_INCOMPLETE(HttpStatus.BAD_REQUEST, "SYSTEM-400-05",
            "버튼을 쓰려면 한국어·영어 버튼 글자와 링크를 모두 입력해 주세요.",
            "팝업·배너 버튼 글자와 링크 중 일부만 있음",
            DisplayTypeCode.ALERT),

    // --- [404] 리소스 없음 ---
    CODE_NOT_FOUND(HttpStatus.NOT_FOUND, "SYSTEM-404-01",
            "존재하지 않는 코드입니다.",
            "공통 코드 조회 결과 없음 codeId={}",
            DisplayTypeCode.ALERT),
    CODE_GROUP_NOT_FOUND(HttpStatus.NOT_FOUND, "SYSTEM-404-02",
            "존재하지 않는 코드 그룹입니다.",
            "코드 그룹 조회 결과 없음 groupCode={}",
            DisplayTypeCode.ALERT),
    DISPLAY_NOT_FOUND(HttpStatus.NOT_FOUND, "SYSTEM-404-03",
            "존재하지 않는 팝업·배너입니다.",
            "팝업·배너 조회 결과 없음 displayId={}",
            DisplayTypeCode.ALERT),
    NOTICE_NOT_FOUND(HttpStatus.NOT_FOUND, "SYSTEM-404-04",
            "존재하지 않는 공지사항입니다.",
            "공지사항 조회 결과 없음 noticeId={}",
            DisplayTypeCode.ALERT),
    FAQ_NOT_FOUND(HttpStatus.NOT_FOUND, "SYSTEM-404-05",
            "존재하지 않는 FAQ입니다.",
            "FAQ 조회 결과 없음 faqId={}",
            DisplayTypeCode.ALERT),

    // --- [409] 중복 ---
    CODE_ALREADY_EXISTS(HttpStatus.CONFLICT, "SYSTEM-409-01",
            "이미 존재하는 코드입니다.",
            "공통 코드 중복 codeId={}",
            DisplayTypeCode.ALERT),

    // --- [500] 내부 장애 ---
    CODE_LOAD_FAILED(HttpStatus.INTERNAL_SERVER_ERROR, "SYSTEM-500-01",
            "코드 정보를 불러오는 중 오류가 발생했습니다.",
            "공통 코드 조회/캐시 적재 실패",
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
