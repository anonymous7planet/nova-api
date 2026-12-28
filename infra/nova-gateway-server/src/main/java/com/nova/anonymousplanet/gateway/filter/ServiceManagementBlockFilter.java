package com.nova.anonymousplanet.gateway.filter;

import com.nova.anonymousplanet.gateway.constant.GatewayErrorCode;
import com.nova.anonymousplanet.gateway.util.NovaGatewayResponseUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.gateway.filter.GatewayFilter;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.Deque;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.gateway.filter
 * fileName : ServiceManagementBlockFilter
 * author : Jinhong Min
 * date : 2026-12-14
 * description :
 * 게이트웨이를 거쳐 하위 서비스의 관리 엔드포인트(/nova/management/**)로 가는 요청을 막는다 (라우트 필터).
 * - 서비스는 게이트웨이에서 온 요청을 믿으므로, 막지 않으면 로그인한 누구나 서비스의 busrefresh·env 등을 호출할 수 있다.
 *   (예: /api/auth/nova/management/busrefresh → auth 서비스의 /nova/management/busrefresh)
 * - 경로 앞부분을 떼어 낸(stripPrefix·rewritePath) "뒤"의 경로로 판단한다.
 * - 서비스(Tomcat·Spring MVC)가 경로를 정리하는 방식(;파라미터 제거, %인코딩 해제, //·./·../ 정리, 대소문자)을
 *   똑같이 적용한 뒤 비교한다. 그래야 /nova;x/management, /nova/./management, /nova/%6Danagement 같은 우회가 막힌다.
 * - 서비스 관리 엔드포인트는 내부망(직접 포트)·Eureka 에서만 쓴다. 외부에는 없는 경로처럼 404 로 답한다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-14      Jinhong Min      최초 생성
 * ==============================================
 */
@Slf4j
public class ServiceManagementBlockFilter implements GatewayFilter {

    static final String MANAGEMENT_BASE_PATH = "/nova/management";
    /** 서비스끼리만 쓰는 API. 서비스에서도 InternalApiInterceptor 가 한 번 더 막는다 */
    static final String INTERNAL_BASE_PATH = "/internal";

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String path = exchange.getRequest().getURI().getRawPath();
        if (isBlockedPath(path)) {
            log.warn("[ServiceManagementBlockFilter] 게이트웨이를 통한 서비스 관리·내부 경로 호출을 막았습니다. path={}", path);
            return NovaGatewayResponseUtils.sendError(exchange, GatewayErrorCode.ROUTE_NOT_FOUND);
        }
        return chain.filter(exchange);
    }

    /**
     * 서비스로 보낼 경로가 관리 경로나 내부 API 인지 확인한다 (서비스가 실제로 해석할 경로로 바꿔서 비교).
     */
    static boolean isBlockedPath(String rawPath) {
        String normalized = normalize(rawPath);
        return isUnder(normalized, MANAGEMENT_BASE_PATH) || isUnder(normalized, INTERNAL_BASE_PATH);
    }

    private static boolean isUnder(String path, String base) {
        return path.equals(base) || path.startsWith(base + "/");
    }

    /**
     * ;파라미터 제거 → %인코딩 해제 → 빈 경로·"."·".." 정리 → 소문자
     */
    static String normalize(String rawPath) {
        if (rawPath == null || rawPath.isEmpty()) {
            return "/";
        }
        String withoutParams = rawPath.replaceAll(";[^/]*", "");
        String decoded;
        try {
            decoded = URLDecoder.decode(withoutParams.replace("+", "%2B"), StandardCharsets.UTF_8);
        } catch (IllegalArgumentException e) {
            decoded = withoutParams; // 잘못된 %인코딩: 서비스도 거절하므로 원문 그대로 비교
        }
        Deque<String> segments = new ArrayDeque<>();
        for (String segment : decoded.replace('\\', '/').split("/")) {
            if (segment.isEmpty() || segment.equals(".")) {
                continue;
            }
            if (segment.equals("..")) {
                segments.pollLast();
                continue;
            }
            segments.addLast(segment);
        }
        return ("/" + String.join("/", segments)).toLowerCase();
    }
}
