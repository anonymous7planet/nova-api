package com.nova.anonymousplanet.gateway.constant;

import com.nova.anonymousplanet.core.constant.DisplayTypeCode;
import com.nova.anonymousplanet.core.constant.error.ErrorCode;
import com.nova.anonymousplanet.core.util.EnumUtils;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.gateway.constant
 * fileName : GatewayErrorCode
 * author : Jinhong Min
 * date : 2026-01-30
 * description : Gateway 에러 코드 (모듈: GATEWAY)
 * 코드 형식은 ErrorCode 참고: {모듈}-{HTTP 상태}-{순번 2자리}
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-01-30      Jinhong Min      최초 생성
 * 2026-12-08      Jinhong Min      코드 형식을 {모듈}-{HTTP 상태}-{순번}으로 변경, 기본 에러 코드 추가, logMessage 추가
 * ==============================================
 */
@Getter
@RequiredArgsConstructor
public enum GatewayErrorCode implements ErrorCode {

    // --- [400] 잘못된 요청 ---
    INVALID_JSON_FORMAT(HttpStatus.BAD_REQUEST, "GATEWAY-400-01",
            "JSON 요청 바디를 읽을 수 없습니다.",
            "요청 본문 JSON 파싱 실패",
            DisplayTypeCode.CONFIRM),

    // --- [401] 인증 ---
    UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "GATEWAY-401-01",
            "로그인이 필요한 서비스입니다.",
            "인증 필요 경로에 인증 정보 없이 접근",
            DisplayTypeCode.NONE),
    TOKEN_INVALID(HttpStatus.UNAUTHORIZED, "GATEWAY-401-02",
            "유효하지 않은 인증 토큰입니다.",
            "액세스 토큰 검증 실패 (서명/형식 오류)",
            DisplayTypeCode.ALERT),
    TOKEN_NOT_FOUND(HttpStatus.UNAUTHORIZED, "GATEWAY-401-03",
            "인증 토큰이 존재하지 않습니다.",
            "Authorization 헤더에 액세스 토큰 없음",
            DisplayTypeCode.ALERT),
    TOKEN_EXPIRED(HttpStatus.UNAUTHORIZED, "GATEWAY-401-04",
            "인증 세션이 만료되었습니다. 다시 로그인해주세요.",
            "액세스 토큰 만료",
            DisplayTypeCode.ALERT),

    // --- [403] 보안·권한 ---
    INVALID_GATEWAY_SECRET(HttpStatus.FORBIDDEN, "GATEWAY-403-01",
            "보안 검증(Secret) 실패했습니다.",
            "Gateway Secret 검증 실패",
            DisplayTypeCode.ALERT),
    IP_RESTRICTED(HttpStatus.FORBIDDEN, "GATEWAY-403-02",
            "허용되지 않은 IP에서의 접근입니다.",
            "허용되지 않은 IP 접근 ip={}",
            DisplayTypeCode.ALERT),
    INSUFFICIENT_ROLE(HttpStatus.FORBIDDEN, "GATEWAY-403-03",
            "해당 기능을 이용할 권한이 없습니다.",
            "권한 부족 requiredRole={}",
            DisplayTypeCode.ALERT),
    USER_SUSPENDED(HttpStatus.FORBIDDEN, "GATEWAY-403-04",
            "이용이 정지된 회원입니다.",
            "정지 회원의 요청 차단",
            DisplayTypeCode.ALERT),

    // --- [404] 리소스 없음 ---
    SERVICE_NOT_FOUND(HttpStatus.NOT_FOUND, "GATEWAY-404-01",
            "요청한 서비스가 존재하지 않습니다.",
            "라우팅 대상 서비스 없음 serviceId={}",
            DisplayTypeCode.ALERT),
    ROUTE_NOT_FOUND(HttpStatus.NOT_FOUND, "GATEWAY-404-02",
            "요청한 API 경로를 찾을 수 없습니다.",
            "매칭되는 라우트 없음 path={}",
            DisplayTypeCode.ALERT),
    USER_NOT_FOUND(HttpStatus.NOT_FOUND, "GATEWAY-404-03",
            "회원정보를 찾을 수 없습니다.",
            "토큰의 회원 정보 조회 실패",
            DisplayTypeCode.LOG),

    // --- [405] 메소드 ---
    METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED, "GATEWAY-405-01",
            "지원하지 않는 HTTP 메소드입니다.",
            "지원하지 않는 HTTP 메소드",
            DisplayTypeCode.LOG),

    // --- [429] 요청 제한 ---
    TOO_MANY_REQUESTS(HttpStatus.TOO_MANY_REQUESTS, "GATEWAY-429-01",
            "요청이 너무 많습니다. 잠시 후 다시 시도해주세요.",
            "Rate Limit 초과",
            DisplayTypeCode.TOAST),

    // --- [502/503/504] 하위 서비스 연결 ---
    BAD_GATEWAY(HttpStatus.BAD_GATEWAY, "GATEWAY-502-01",
            "연결된 서비스의 응답이 올바르지 않습니다.",
            "하위 서비스 응답 오류",
            DisplayTypeCode.ALERT),
    SERVICE_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "GATEWAY-503-01",
            "연결된 서비스가 응답할 수 없는 상태입니다.",
            "하위 서비스 연결 실패",
            DisplayTypeCode.ALERT),
    CIRCUIT_BREAKER_OPEN(HttpStatus.SERVICE_UNAVAILABLE, "GATEWAY-503-02",
            "서비스 이용이 일시적으로 원활하지 않습니다. 잠시 후 다시 시도해주세요.",
            "서킷 브레이커 OPEN 상태로 요청 차단",
            DisplayTypeCode.ALERT),
    LOAD_BALANCER_ERROR(HttpStatus.SERVICE_UNAVAILABLE, "GATEWAY-503-03",
            "가용한 서비스 인스턴스를 찾을 수 없습니다.",
            "가용 인스턴스 없음 (Eureka 등록 확인 필요)",
            DisplayTypeCode.LOG),
    GATEWAY_TIMEOUT(HttpStatus.GATEWAY_TIMEOUT, "GATEWAY-504-01",
            "연결된 서비스의 응답 시간이 초과되었습니다.",
            "하위 서비스 응답 시간 초과",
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

    /**
     * 에러 코드 문자열(예: GATEWAY-401-02)로 enum 조회
     */
    public static GatewayErrorCode fromCode(String code) {
        return EnumUtils.fromCode(GatewayErrorCode.class, code);
    }
}
