package com.nova.anonymousplanet.core.filter;

import org.springframework.core.Ordered;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.core.filter
 * fileName : FilterOrder
 * author : Jinhong Min
 * date : 2026-03-04
 * description :
 * 모든 filter 순서 관리
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-03-04      Jinhong Min      최초 생성
 * 2026-12-15      Jinhong Min      표준 추적 필터(ServerHttpObservationFilter) 자리를 비우도록 순서 조정
 * ==============================================
 */
public interface FilterOrder {
    // 0단계: MDC 정리. 가장 바깥에서 감싸야 다른 필터가 요청 처리 뒤에 남기는 로그에도 MDC가 붙는다
    int MDC_CLEAR_FILTER = Ordered.HIGHEST_PRECEDENCE;

    // 1단계: 인프라/로깅 계층 (MDC 정보 주입)
    // MDC_CLEAR_FILTER + 1 은 Spring의 ServerHttpObservationFilter 자리다. 여기서 추적이 시작되고 traceId·spanId가 MDC에 들어간다
    int TRACE_FILTER = MDC_CLEAR_FILTER + 2;                // 추적 번호를 응답 헤더로 전달
    int MDC_SETUP_FILTER = TRACE_FILTER + 1;                // 로그 설정

    // 2단계: 보안 검증 계층 (인증 필터 전처리)
    int SWAGGER_KEY_FILTER = MDC_SETUP_FILTER + 10;         // 로그 설정 직후 검증
    int GATEWAY_SECRET_FILTER = SWAGGER_KEY_FILTER + 10;

    // 3단계: 비즈니스 공통 계층
    int COMMON_CONTEXT_FILTER = 0;
}
