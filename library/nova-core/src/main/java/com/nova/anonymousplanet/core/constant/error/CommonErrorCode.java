package com.nova.anonymousplanet.core.constant.error;

import com.nova.anonymousplanet.core.constant.DisplayTypeCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.core.constant.error
 * fileName : CommonErrorCode
 * author : Jinhong Min
 * date : 2026-02-27
 * description : 전사 공통 에러 코드 (모듈: COMMON)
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
public enum CommonErrorCode implements ErrorCode {

    // --- [00] 범용 HTTP 오류 ---
    BAD_REQUEST(HttpStatus.BAD_REQUEST, "COMMON-400-00",
            "잘못 된 요청입니다.",
            "잘못된 요청",
            DisplayTypeCode.ALERT),
    UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "COMMON-401-00",
            "로그인 후 다시 시도해주세요.",
            "인증 정보 없음",
            DisplayTypeCode.ALERT),
    FORBIDDEN(HttpStatus.FORBIDDEN, "COMMON-403-00",
            "접근 권한이 부족합니다.",
            "접근 권한 없음",
            DisplayTypeCode.ALERT),
    NOT_FOUND(HttpStatus.NOT_FOUND, "COMMON-404-00",
            "요청하신 정보를 찾을 수 없습니다.",
            "리소스 조회 결과 없음",
            DisplayTypeCode.ALERT),
    METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED, "COMMON-405-00",
            "지원하지 않는 요청 방식입니다.",
            "지원하지 않는 HTTP 메소드 method={}",
            DisplayTypeCode.LOG),
    CONFLICT(HttpStatus.CONFLICT, "COMMON-409-00",
            "이미 존재하는 데이터이거나 상태가 맞지 않습니다.",
            "데이터 중복 또는 상태 충돌",
            DisplayTypeCode.ALERT),
    GONE(HttpStatus.GONE, "COMMON-410-00",
            "더 이상 제공되지 않는 정보입니다.",
            "더 이상 제공되지 않는 리소스 요청",
            DisplayTypeCode.ALERT),
    PAYLOAD_TOO_LARGE(HttpStatus.PAYLOAD_TOO_LARGE, "COMMON-413-00",
            "요청 데이터(파일) 크기가 허용 범위를 초과했습니다.",
            "요청 크기 제한 초과",
            DisplayTypeCode.ALERT),
    UNSUPPORTED_MEDIA_TYPE(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "COMMON-415-00",
            "지원하지 않는 요청 형식입니다.",
            "지원하지 않는 Content-Type contentType={}",
            DisplayTypeCode.LOG),
    TOO_MANY_REQUESTS(HttpStatus.TOO_MANY_REQUESTS, "COMMON-429-00",
            "요청 횟수를 초과했습니다. 잠시 후 시도해주세요.",
            "요청 횟수 제한 초과",
            DisplayTypeCode.TOAST),
    INTERNAL_SERVER_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "COMMON-500-00",
            "서버 내부 장애가 발생했습니다.",
            "처리되지 않은 서버 내부 예외",
            DisplayTypeCode.ALERT),
    BAD_GATEWAY(HttpStatus.BAD_GATEWAY, "COMMON-502-00",
            "외부 서버의 응답이 올바르지 않습니다.",
            "외부 서버 응답 오류",
            DisplayTypeCode.ALERT),
    SERVICE_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "COMMON-503-00",
            "서버 점검 중이거나 과부하 상태입니다.",
            "서비스 이용 불가 상태",
            DisplayTypeCode.ALERT),
    GATEWAY_TIMEOUT(HttpStatus.GATEWAY_TIMEOUT, "COMMON-504-00",
            "외부 서버 응답 대기 시간이 초과되었습니다.",
            "외부 서버 응답 시간 초과",
            DisplayTypeCode.ALERT),

    // --- [400] 유효성 검증·요청 형식 ---
    INVALID_INPUT_VALUE(HttpStatus.BAD_REQUEST, "COMMON-400-01",
            "입력 값이 유효하지 않습니다. 정보를 확인해주세요.",
            "입력값 유효성 검증 실패",
            DisplayTypeCode.ALERT),
    INVALID_TYPE_VALUE(HttpStatus.BAD_REQUEST, "COMMON-400-02",
            "정의되지 않은 코드값이 전달되었습니다.",
            "정의되지 않은 코드값 입력",
            DisplayTypeCode.ALERT),
    INVALID_PARAMETER(HttpStatus.BAD_REQUEST, "COMMON-400-03",
            "요청 파라미터가 비즈니스 규칙에 어긋납니다.",
            "비즈니스 규칙에 어긋난 파라미터",
            DisplayTypeCode.ALERT),
    INVALID_ENUM(HttpStatus.BAD_REQUEST, "COMMON-400-04",
            "정의되지 않은 코드값이 전달되었습니다.",
            "정의되지 않은 Enum 코드 입력",
            DisplayTypeCode.ALERT),
    INVALID_ENUM_VALUE(HttpStatus.BAD_REQUEST, "COMMON-400-05",
            "필드의 값이 유효하지 않습니다.([{}]에 코드 [{}]가 존재하지 않습니다.)",
            "Enum 변환 실패 type={} code={}",
            DisplayTypeCode.LOG),
    MISSING_PARAMETER(HttpStatus.BAD_REQUEST, "COMMON-400-06",
            "필수 요청 값이 누락되었습니다.",
            "필수 요청 값 누락 name={}",
            DisplayTypeCode.ALERT),
    TYPE_MISMATCH(HttpStatus.BAD_REQUEST, "COMMON-400-07",
            "요청 값의 형식이 올바르지 않습니다.",
            "요청 값 타입 변환 실패 name={} value={}",
            DisplayTypeCode.ALERT),
    INVALID_JSON_FORMAT(HttpStatus.BAD_REQUEST, "COMMON-400-08",
            "요청 본문을 읽을 수 없습니다. 형식을 확인해주세요.",
            "요청 본문 JSON 파싱 실패",
            DisplayTypeCode.ALERT),

    // --- [401/403] 인증·권한 ---
    AUTH_UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "COMMON-401-01",
            "로그인이 필요한 서비스입니다.",
            "인증 필요 리소스에 미인증 접근",
            DisplayTypeCode.ALERT),
    AUTH_FORBIDDEN(HttpStatus.FORBIDDEN, "COMMON-403-01",
            "해당 리소스에 접근할 권한이 없습니다.",
            "권한 부족으로 리소스 접근 거부",
            DisplayTypeCode.ALERT),
    GATEWAY_SECRET_INVALID(HttpStatus.FORBIDDEN, "COMMON-403-02",
            "비정상적인 접근이 감지되었습니다.",
            "Gateway Secret 헤더 누락 또는 불일치 (Gateway 우회 의심)",
            DisplayTypeCode.ALERT),

    // --- [404] 리소스 없음 ---
    NOT_FOUND_ENDPOINT(HttpStatus.NOT_FOUND, "COMMON-404-01",
            "존재하지 않는 엔드포인트입니다.",
            "매핑되지 않은 엔드포인트 요청 method={} path={}",
            DisplayTypeCode.LOG),

    // --- [500] 내부 장애·외부 연동 ---
    DATABASE_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "COMMON-500-01",
            "데이터베이스 처리 중 오류가 발생했습니다.",
            "DB 처리 실패",
            DisplayTypeCode.ALERT),
    DATA_INTEGRITY_VIOLATION(HttpStatus.INTERNAL_SERVER_ERROR, "COMMON-500-02",
            "데이터 정합성 문제가 발생했습니다.",
            "DB 무결성 제약 조건 위반",
            DisplayTypeCode.ALERT),
    INFRASTRUCTURE_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "COMMON-500-03",
            "시스템 점검 중입니다. 서비스 이용에 불편을 드려 죄송합니다.",
            "인프라(Redis/Kafka 등) 연동 실패",
            DisplayTypeCode.ALERT),
    MESSAGE_SEND_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "COMMON-500-04",
            "이벤트 메시지 전송에 실패했습니다.",
            "Kafka 이벤트 발행 실패 topic={}",
            DisplayTypeCode.ALERT),
    EXTERNAL_API_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "COMMON-500-05",
            "외부 서비스 연동에 실패했습니다.",
            "외부 API 호출 실패",
            DisplayTypeCode.ALERT),
    CACHE_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "COMMON-500-06",
            "일시적인 오류가 발생했습니다. 잠시 후 다시 시도해주세요.",
            "캐시 처리 실패",
            DisplayTypeCode.ALERT),
    FILE_PROCESSING_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "COMMON-500-07",
            "파일 처리 중 오류가 발생했습니다.",
            "파일 처리 실패",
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
