package com.nova.anonymousplanet.core.constant;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.stream.Stream;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.core.constant
 * fileName : SecurityConstants
 * author : Jinhong Min
 * date : 2026-03-05
 * description :
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-03-05      Jinhong Min      최초 생성
 * 2026-12-09      Jinhong Min      로그아웃 경로 분리: /token/refresh/** 제거, /v1/logout 추가
 * 2026-12-14      Jinhong Min      서비스용 검사 제외 경로(SERVICE_IGNORED_PATH_PATTERNS) 추가
 * 2026-12-14      Jinhong Min      관리 경로 공개 범위 축소: 헬스체크만 공개, 나머지 관리 경로는 MANAGEMENT_PATH_PATTERN 으로 분리
 * 2026-12-22      Jinhong Min      업무 API 공개 주소(public 규칙, 로그인 등)를 게이트웨이 설정으로 이동
 * ==============================================
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class SecurityConstants {

    // [1] 누구나 볼 수 있는 모니터링 경로: 헬스체크만 (로드밸런서·Eureka 가 확인)
    public static final List<String> MONITORING_PATHS = List.of(
            "/health",
            "/nova/management/health",
            "/nova/management/health/**"
    );

    // 관리 엔드포인트 전체(busrefresh·metrics 등). 공개 경로에 넣지 않는다 → 게이트웨이에서는 최고관리자(SYSTEM)만 허용
    public static final String MANAGEMENT_PATH_PATTERN = "/nova/management/**";

    // [2] Swagger 및 API 문서 관련 경로
    public static final List<String> SWAGGER_PATHS = List.of(
            // 1. 기본 API 문서 및 설정 관련 (Wildcard 통합)
            "/v3/api-docs/**",
            "/*/v3/api-docs/**",
            "/*/swagger-resources/**",
            "/*/swagger-dynamic/**",
            "/*/configuration/**",
            "/swagger-dynamic/**",
            // 2. UI 및 정적 리소스 관련
            "/swagger-ui/**",
            "/swagger-ui.html",      // 통합 Swagger 첫 주소 (/swagger-ui/index.html 로 이동)
            "/*/swagger-ui.html",
            "/*/webjars/**"
    );

    // [3] 정적 리소스 및 파비콘
    public static final List<String> STATIC_RESOURCE_PATHS = List.of(
            "/.well-known",
            "/favicon.ico",
            "/favicon-32x32.png",
            "/favicon-16x16.png"
    );

    // [최종] 게이트웨이가 로그인 없이 통과시키는 인프라 경로 (헬스체크·Swagger·정적 파일)
    // 로그인·공통 코드 같은 업무 API 공개 주소는 코드가 아니라 게이트웨이 설정(nova.security.free-paths)에서 관리한다.
    public static final List<String> SYSTEM_FREE_PATH_PATTERNS = Stream.of(
                    MONITORING_PATHS,
                    SWAGGER_PATHS,
                    STATIC_RESOURCE_PATHS
            )
            .flatMap(List::stream)
            .toList();


    /**
     * 서비스 포트에서 보안 검사(시크릿·출처 IP)를 완전히 건너뛰는 경로.
     * 헬스체크·Swagger·정적 파일만 둔다. 로그인·공개 API·관리 엔드포인트는 여기 넣지 않는다
     * (서비스에서는 로그인만 면제되고, 게이트웨이·허용 IP에서 온 요청인지는 항상 확인한다).
     */
    public static final List<String> SERVICE_IGNORED_PATH_PATTERNS = Stream.of(
                    List.of("/health", "/nova/management/health", "/nova/management/health/**"),
                    SWAGGER_PATHS,
                    STATIC_RESOURCE_PATHS
            )
            .flatMap(List::stream)
            .toList();

    // FilterRegistrationBean 등 서블릿 필터용 (별표 하나 패턴으로 변환용)
    public static final List<String> SWAGGER_SERVLET_FREE_PATH_PATTERNS = List.of(
            "/v3/api-docs/*",
            "/swagger-ui/*",
            "/swagger-ui.html"
    );

    public static final List<String> SERVLET_FREE_PATH_PATTERNS = Stream.of(
                SWAGGER_SERVLET_FREE_PATH_PATTERNS
            )
            .flatMap(List::stream)
            .toList();
}
