package com.nova.anonymousplanet.gateway.filter.order;

import org.springframework.core.Ordered;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.gateway.filter.order
 * fileName : FilterOrder
 * author : Jinhong Min
 * date : 2025-11-15
 * description :
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2025-11-15      Jinhong Min      최초 생성
 * ==============================================
 */
public interface FilterOrder {

    /**
     * -1: Exception Handler (GlobalErrorHandler)
     * → 스프링 WebFlux에서 WebExceptionHandler는 GlobalFilter보다 우선순위가 높음
     * → 모든 단계에서 발생하는 예외를 Catch하여 공통 포맷으로 응답.
     */
    int GLOBAL_ERROR_HANDLER = -1;

    /**
     * 가장 먼저: 클라이언트가 보낸 게이트웨이 전용 헤더(X-User-*, X-Gateway-Secret 등) 제거
     * → 이후 필터가 넣는 값만 하위 서비스에 전달되도록 (사용자 위조 방지)
     */
    int STRIP_INTERNAL_HEADERS = Ordered.HIGHEST_PRECEDENCE;

    /**
     * 추적 번호 전달 필터 (헤더 제거 바로 다음)
     * → Micrometer Tracing이 만든 traceId·spanId를 로그와 오류 응답에서 쓰도록 저장
     */
    int TRACE_ID = STRIP_INTERNAL_HEADERS + 1;

    /**
     * 클라이언트 IP 결정 (믿을 수 있는 프록시가 붙인 X-Forwarded-For 만 신뢰)
     * → 로그 MDC 필터(HIGHEST_PRECEDENCE + 10)보다 먼저
     */
    int CLIENT_IP_RESOLVE = STRIP_INTERNAL_HEADERS + 2;


    /**
     * 5: Client IP / User-Agent 수집 필터
     * → 추적 ID가 있다면, 그 다음으로 사용자 정보 수집
     * → Client IP, User-Agent 등 접속 기기 정보 수집.
     */
    @Deprecated
    int CLIENT_INFO = 5;

    /**
     * 10: CustomHeader 검증 필터
     * → public에 해당하는 API도 CustomHeader검증 필요
     */
    int CUSTOM_HEADER = 10;

    /**
     *
     * 20: Locale Resolution Filter
     * → 헤더 기반 Locale을 정해서 downstream 서비스로 전달
     * → 헤더의 Accept-Language 기반 다국어 설정 전달.
     */
    int LOCALE = 20;

    /**
     * 25: 요청 수 제한 (RateLimitFilter)
     * → X-Nova-Secret 검증을 통과한 요청만 센다. 넘으면 서비스로 보내지 않고 429 응답.
     */
    int RATE_LIMIT = 25;


    /**
     * 40: UserHeaderFilter
     * → SecurityContext에서 UUID를 꺼내 Long ID 등으로 변환 후 하위 서비스용 헤더 주입.
     */
    int USER_HEADER = 40;

    /**
     * 50: 서킷 브레이커 (라우트 필터)
     * → 앞 필터가 거절한 요청(403·429)은 세지 않도록 게이트웨이 검사가 모두 끝난 뒤에 둔다.
     */
    int CIRCUIT_BREAKER = 50;

    // 30: JWT 인증 필터
    // → JWT 검증 및 사용자 정보(id, uuid, role, status, internal-auth) 헤더 주입, whiteList검사 포함
    @Deprecated
    int JWT_AUTH = 30;

    /**
     * 100: Access Log
     * → 정상/에러 포함 모든 요청 기록
     * → 최종 요청 처리 결과(Status Code) 및 수행 시간 기록.
     */
    int ACCESS_LOG = 100;


    /**
     * 110: Slow Log
     * → 처리 시간 임계치 초과 시만 기록
     * → 임계치 초과 요청에 대한 상세 경고 로그 기록.
     */
    int SLOW_LOG = 110;

}
