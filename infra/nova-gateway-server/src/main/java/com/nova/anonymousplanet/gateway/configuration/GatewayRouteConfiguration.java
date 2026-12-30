package com.nova.anonymousplanet.gateway.configuration;

import java.util.List;
import java.util.ArrayList;
import com.nova.anonymousplanet.core.constant.LogContextCode;
import com.nova.anonymousplanet.core.util.SecretUtils;
import com.nova.anonymousplanet.gateway.configuration.properties.NovaGatewayNetworkProperties;
import com.nova.anonymousplanet.gateway.configuration.properties.NovaGatewaySecurityProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.cloud.gateway.filter.GatewayFilter;
import org.springframework.cloud.gateway.filter.factory.SpringCloudCircuitBreakerFilterFactory;
import org.springframework.cloud.gateway.route.Route;
import com.nova.anonymousplanet.gateway.filter.ServiceManagementBlockFilter;
import com.nova.anonymousplanet.gateway.filter.order.FilterOrder;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.Buildable;
import org.springframework.cloud.gateway.route.builder.GatewayFilterSpec;
import org.springframework.cloud.gateway.route.builder.PredicateSpec;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.gateway.configuration
 * fileName : GatewayRouteConfiguration
 * author : Jinhong Min
 * date : 2025-11-10
 * description :
 * GatewayRouteConfig
 * - Java-based routing configuration
 * - Each route applies logging and authentication filters
 * - Swagger 문서 라우트(/nova-xxx-service/v3/api-docs)는 Swagger 를 켜도 되는 환경(local·dev + nova.swagger.enabled)에서만 만든다.
 *   운영(prod·staging)에서는 SwaggerGuardEnvironmentPostProcessor 가 nova.swagger.enabled 를 false 로 고정한다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2025-11-10      Jinhong Min      최초 생성
 * 2026-12-14      Jinhong Min      Swagger 라우트를 Swagger 허용 환경에서만 등록, 경로를 API 문서(/v3/api-docs)로 좁힘
 * 2026-12-14      Jinhong Min      user-service 라우트(/api/user/**)와 Swagger 문서 라우트 추가
 * 2026-12-15      Jinhong Min      서비스마다 서킷 브레이커 적용 (값: resilience4j.* 설정)
 * 2026-12-18      Jinhong Min      user-service 라우트 삭제 (서비스 삭제)
 * ==============================================
 */
@Configuration
@EnableConfigurationProperties({NovaGatewaySecurityProperties.class, NovaGatewayNetworkProperties.class})
@RequiredArgsConstructor
public class GatewayRouteConfiguration {

    private final SpringCloudCircuitBreakerFilterFactory circuitBreakerFilterFactory;

    @Value("${spring.application.name}")
    private String serviceName;

    @Value("${nova.security.x-gateway-secret:}")
    private String gatewaySecret;

    /** 채팅 신호(웹소켓) 연결 주소. member 의 ChatSocketConfiguration.PATH 와 짝이다 */
    public static final String CHAT_SOCKET_PATH = "/api/member/v1/chat-socket";

    /** 앱·관리자 웹이 새 주소로 바꾸기 전까지 받는 예전 채팅 신호 주소 */
    public static final String LEGACY_CHAT_SOCKET_PATH = "/api/auth/v1/chat-socket";

    /**
     * auth 에서 member 로 옮긴 기능의 예전 주소. 프론트가 /api/member 로 바꾸면 지운다.
     * 가입과 비밀번호·약관·탈퇴(/members/me/password, agreements, withdraw)는 auth 에 남는다.
     */
    static final String[] LEGACY_MEMBER_PATHS = legacyMemberPaths();

    private static String[] legacyMemberPaths() {
        List<String> paths = new ArrayList<>(List.of("/api/auth/v1/members/me", "/api/auth/v1/members/*/profile-images/**"));
        for (String me : List.of("approval", "modes", "preference", "profile", "profile-images", "sanctions", "service-mode")) {
            paths.add("/api/auth/v1/members/me/" + me + "/**");
        }
        for (String resource : List.of("blocks", "chat-rooms", "friend-requests", "friends", "guest-inquiries", "inquiries",
                "notifications", "recommendations", "reports", "surveys")) {
            paths.add("/api/auth/v1/" + resource + "/**");
        }
        for (String resource : List.of("guest-inquiries", "inquiries", "manual-matchings", "matching-weights", "members", "reports",
                "sanctions", "statistics", "survey-questions", "todos")) {
            paths.add("/api/auth/v1/admin/" + resource + "/**");
        }
        return paths.toArray(String[]::new);
    }

    /** Swagger 문서 라우트 id 끝말 (CustomHeaderFilter 가 이 라우트는 X-Nova-Secret 검사를 건너뛴다) */
    public static final String SWAGGER_ROUTE_SUFFIX = "-api-docs";

    /** Swagger 허용 여부 (운영에서는 SwaggerGuardEnvironmentPostProcessor 가 항상 false 로 만든다) */
    @Value("${nova.swagger.enabled:false}")
    private boolean swaggerEnabled;

    @Value("${nova.swagger.header-name:X-Nova-Swagger-Key}")
    private String headerName;

    @Value("${nova.swagger.header-value:}")
    private String headerValue;

    /** 하위 서비스 관리 경로(/nova/management/**) 차단 필터. 모든 라우트에 경로를 바꾼 뒤 붙인다 */
    private static final ServiceManagementBlockFilter SERVICE_MANAGEMENT_BLOCK = new ServiceManagementBlockFilter();

    @Bean
    public RouteLocator routeLocator(RouteLocatorBuilder builder,
                                     NovaGatewaySecurityProperties novaGatewaySecurityProperties // 👈 위에서 만든 클래스 주입
    ) {
        // 게이트웨이 시크릿이 비어 있으면 하위 서비스에 빈 값이 전달되므로 시작 단계에서 막는다
        SecretUtils.require(gatewaySecret, "nova.security.x-gateway-secret");

        RouteLocatorBuilder.Builder routes = builder.routes()
                .route("system-service", this::createSystemServiceRoute)
                .route("notification-service", this::createNotificationServiceRoute)
                .route("auth-chat-socket", this::createChatSocketRoute) // member-service, auth-service 보다 먼저 확인해야 한다
                .route("member-legacy", this::createLegacyMemberRoute) // auth-service 보다 먼저 확인해야 한다
                .route("auth-service", this::createAuthServiceRoute)
                .route("member-service", this::createMemberServiceRoute);
        if (swaggerEnabled) {
            // Swagger 를 켰으면 서비스로 넘길 Swagger 키가 반드시 있어야 한다
            SecretUtils.require(headerValue, "nova.swagger.header-value");
            routes.route("system-api-docs", this::createSystemServiceSwaggerRoute)
                    .route("notification-api-docs", this::createNotificationServiceSwaggerRoute)
                    .route("auth-api-docs", this::createAuthServiceSwaggerRoute)
                    .route("member-api-docs", this::createMemberServiceSwaggerRoute);
        }
        return routes.build();
    }


    /**
     * System Service 라우팅 정의
     */
    private Buildable<Route> createSystemServiceRoute(PredicateSpec r) {
        return r.path("/api/system/**")
                .filters(
                        f -> applyCommonFilters(f, "system-service")
                        // /api/system/ 부분을 뒤에 오는 모든 것($1)으로 교체
//                          .rewritePath("/api/system/(?<segment>.*)", "/${segment}")

                )
                .uri("lb://NOVA-SYSTEM-SERVICE");
    }

    /**
     * Notification Service 라우팅 정의
     */
    private Buildable<Route> createNotificationServiceRoute(PredicateSpec r) {
        return r.path("/api/notification/**")
                .filters(
                        f -> applyCommonFilters(f, "notification-service")
                )
                .uri("lb://NOVA-NOTIFICATION-SERVICE");
    }

    /**
     * Auth Service 라우팅 정의
     */
    private Buildable<Route> createAuthServiceRoute(PredicateSpec r) {
        return r
                .path("/api/auth/**")
                .filters(
                        f -> applyCommonFilters(f, "auth-service")
                )
                .uri("lb://NOVA-AUTH-SERVICE");
    }

    /**
     * Member Service 라우팅 정의
     */
    private Buildable<Route> createMemberServiceRoute(PredicateSpec r) {
        return r
                .path("/api/member/**")
                .filters(
                        f -> applyCommonFilters(f, "member-service")
                )
                .uri("lb://NOVA-MEMBER-SERVICE");
    }


    /** member 로 옮긴 기능을 예전 주소(/api/auth/...)로 부른 요청 */
    private Buildable<Route> createLegacyMemberRoute(PredicateSpec r) {
        return r
                .path(LEGACY_MEMBER_PATHS)
                .filters(
                        f -> applyCommonFilters(f, "member-service")
                )
                .uri("lb://NOVA-MEMBER-SERVICE");
    }

    /**
     * 채팅 신호(웹소켓) 라우팅. 연결을 계속 켜 두므로 서킷 브레이커의 시간 제한(10초)을 붙이지 않는다.
     * 앱은 Origin 을 자동으로 붙이는데 게이트웨이의 웹소켓 기능과 서비스가 이 값이 다른 주소면 막으므로 뗀다 (이유는 CorsCustomConfiguration)
     */
    private Buildable<Route> createChatSocketRoute(PredicateSpec r) {
        return r.path(CHAT_SOCKET_PATH, LEGACY_CHAT_SOCKET_PATH)
                .filters(f -> applyHeaderFilters(f).removeRequestHeader(HttpHeaders.ORIGIN))
                .uri("lb://NOVA-MEMBER-SERVICE");
    }

    /**
     * 전사 공통 필터 적용 (Project Nova 보안 전략)
     * 1. Prefix 제거 (/api/service-name/** -> /**)
     * 2. JWT 인증 및 UUID -> Long ID 변환 필터 적용
     * 3. Gateway Secret 및 호출 서비스명 헤더 주입
     * 4. 서킷 브레이커 (서비스마다 따로. 한 서비스가 멈춰도 다른 서비스는 계속 쓸 수 있다)
     */
    private GatewayFilterSpec applyCommonFilters(GatewayFilterSpec f, String circuitBreakerName) {
        return applyHeaderFilters(f)
                .filter(circuitBreaker(circuitBreakerName), FilterOrder.CIRCUIT_BREAKER);
    }

    private GatewayFilterSpec applyHeaderFilters(GatewayFilterSpec f) {
        return f.stripPrefix(2)
                .filter(SERVICE_MANAGEMENT_BLOCK) // 경로를 줄인 뒤 확인: 서비스 관리 경로는 외부에 열지 않는다
                .addRequestHeader(LogContextCode.GATEWAY_SECRET.getHeaderKey(), gatewaySecret)
                .addRequestHeader(LogContextCode.SERVICE_NAME.getHeaderKey(), serviceName);
    }

    /**
     * 표준 서킷 브레이커 필터. 연결 실패와 시간 초과만 실패로 센다.
     * 서비스가 보낸 오류 응답(500 등)은 세지 않고 그대로 전달한다 (API 하나의 버그로 서비스 전체가 끊기지 않도록).
     */
    private GatewayFilter circuitBreaker(String name) {
        return circuitBreakerFilterFactory.apply(config -> config.setName(name));
    }

    /**
     * Swagger 문서 라우트가 받는 경로: 해당 서비스의 API 문서(JSON)만. 예전처럼 /nova-xxx-service/** 로 열면
     * 일반 API 까지 Swagger 키를 붙여 그대로 넘기는 우회 통로가 된다.
     */
    static String[] apiDocsPaths(String serviceId) {
        return new String[]{"/" + serviceId + "/v3/api-docs", "/" + serviceId + "/v3/api-docs/**"};
    }

    private Buildable<Route> createSystemServiceSwaggerRoute(PredicateSpec r) {
        return r
                .path(apiDocsPaths("nova-system-service"))
                .filters(f -> f
                        .rewritePath("/nova-system-service/(?<segment>.*)", "/${segment}")
                        .filter(SERVICE_MANAGEMENT_BLOCK)
                        .addRequestHeader(LogContextCode.GATEWAY_SECRET.getHeaderKey(), gatewaySecret)
                        .addRequestHeader(headerName, headerValue)
                )
                .uri("lb://NOVA-SYSTEM-SERVICE");
    }

    private Buildable<Route> createNotificationServiceSwaggerRoute(PredicateSpec r) {
        return r
                .path(apiDocsPaths("nova-notification-service"))
                .filters(f -> f
                        .rewritePath("/nova-notification-service/(?<segment>.*)", "/${segment}")
                        .filter(SERVICE_MANAGEMENT_BLOCK)
                        .addRequestHeader(LogContextCode.GATEWAY_SECRET.getHeaderKey(), gatewaySecret)
                        .addRequestHeader(headerName, headerValue)
                )
                .uri("lb://NOVA-NOTIFICATION-SERVICE");
    }

    private Buildable<Route> createAuthServiceSwaggerRoute(PredicateSpec r) {
        return r
                .path(apiDocsPaths("nova-auth-service"))
                .filters(f -> f
                        .rewritePath("/nova-auth-service/(?<segment>.*)", "/${segment}")
                        .filter(SERVICE_MANAGEMENT_BLOCK)
                        .addRequestHeader(LogContextCode.GATEWAY_SECRET.getHeaderKey(), gatewaySecret)
                        .addRequestHeader(headerName, headerValue)
                )
                .uri("lb://NOVA-AUTH-SERVICE");
    }

    private Buildable<Route> createMemberServiceSwaggerRoute(PredicateSpec r) {
        return r
                .path(apiDocsPaths("nova-member-service"))
                .filters(f -> f
                        .rewritePath("/nova-member-service/(?<segment>.*)", "/${segment}")
                        .filter(SERVICE_MANAGEMENT_BLOCK)
                        .addRequestHeader(LogContextCode.GATEWAY_SECRET.getHeaderKey(), gatewaySecret)
                        .addRequestHeader(headerName, headerValue)
                )
                .uri("lb://NOVA-MEMBER-SERVICE");
    }

    /**
     * @param builder
     * @return
     */
//    @Bean
//    public RouteLocator routeLocator(RouteLocatorBuilder builder) {
//        return builder.routes()
//
//            // ------------------------------------------------------------------
//            // nova-auth-service
//            // ------------------------------------------------------------------
//            .route("auth-service", r -> r
//                .path("/api/auth/**")                    // /api/auth/** 경로를 nova-auth-service로 전달
//                .filters(f -> f
//                        .stripPrefix(1)                      // /api 제거 후 /v1/auth/** 로 전달
//                    // ======= 아래는 참고 가능한 필터 옵션들 =======
//                    // .addRequestHeader("X-Gateway", "nova-gateway")  // 요청 헤더 추가
//                    // .addResponseHeader("X-Response-Time", "#{T(System).currentTimeMillis()}")  // 응답 헤더 추가
//                    // .removeRequestHeader("Cookie")       // 특정 요청 헤더 제거
//                    // .rewritePath("/api/auth/(?<segment>.*)", "/${segment}") // 정규식 기반 경로 재작성
//                    // .prefixPath("/internal")             // 요청 경로 앞에 prefix 추가
//                    // .setPath("/newpath")                 // 요청 URI 자체 변경
//                    // .retry(config -> config.setRetries(3).setStatuses(HttpStatus.INTERNAL_SERVER_ERROR)) // 재시도 설정
//                    // .requestRateLimiter(config -> {      // 요청 제한 (Redis 필요)
//                    //     config.setRateLimiter(redis -> redis.setReplenishRate(5).setBurstCapacity(10));
//                    //     config.setStatusCode(HttpStatus.TOO_MANY_REQUESTS);
//                    // })
//                    // .circuitBreaker(config -> config     // 장애 격리용 회로차단기
//                    //     .setName("authCircuitBreaker")
//                    //     .setFallbackUri("forward:/fallback/auth"))
//                    // .preserveHostHeader()                // 원본 Host 헤더 유지
//                    // .rewriteResponseHeader("Location", "http://localhost", "https://nova.app") // 응답 헤더 재작성
//                )
//                .uri("lb://nova-auth-service"))          // 로드밸런서 기반 서비스 URI
//
//            // ------------------------------------------------------------------
//            // nova-user-service
//            // ------------------------------------------------------------------
//            .route("user-service", r -> r
//                .path("/api/users/**")
//                .filters(f -> f
//                        .stripPrefix(2)
//                    // .addRequestParameter("source", "gateway")   // 요청 파라미터 추가
//                    // .removeResponseHeader("Server")             // 응답 헤더 제거
//                    // .retry(retryConfig -> retryConfig
//                    //     .setRetries(2)
//                    //     .setStatuses(HttpStatus.BAD_GATEWAY, HttpStatus.INTERNAL_SERVER_ERROR))
//                    // .requestSize(10 * 1024 * 1024)              // 요청 크기 제한 (10MB)
//                )
//                .uri("lb://nova-user-service"))
//
//            // ------------------------------------------------------------------
//            // nova-matching-service
//            // ------------------------------------------------------------------
//            .route("matching-service", r -> r
//                .path("/api/matching/**")
//                .filters(f -> f
//                        .stripPrefix(2)
//                    // .hystrix(config -> config
//                    //     .setName("matchingFallback")
//                    //     .setFallbackUri("forward:/fallback/matching"))
//                    // .retry(retryConfig -> retryConfig.setRetries(3))
//                    // .requestRateLimiter(config -> config
//                    //     .setRateLimiter(redis -> redis.setReplenishRate(10).setBurstCapacity(20))
//                    //     .setStatusCode(HttpStatus.TOO_MANY_REQUESTS))
//                )
//                .uri("lb://nova-matching-service"))
//
//            // ------------------------------------------------------------------
//            // nova-admin-service (예: 관리자 페이지 API)
//            // ------------------------------------------------------------------
//            .route("admin-service", r -> r
//                .path("/api/admin/**")
//                .filters(f -> f
//                        .stripPrefix(2)
//                    // .addRequestHeader("X-Admin-Token", "true")
//                    // .circuitBreaker(config -> config
//                    //     .setName("adminCircuitBreaker")
//                    //     .setFallbackUri("forward:/fallback/admin"))
//                )
//                .uri("lb://nova-admin-service"))
//
//            .build();
//    }
}