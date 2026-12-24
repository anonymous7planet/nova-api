package com.nova.anonymousplanet.gateway.configuration.security;

import org.springframework.boot.web.server.context.WebServerInitializedEvent;
import org.springframework.context.ApplicationListener;
import org.springframework.security.web.server.util.matcher.ServerWebExchangeMatcher;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.net.InetSocketAddress;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.gateway.configuration.security
 * fileName : ManagementPortExchangeMatcher
 * author : Jinhong Min
 * date : 2026-12-14
 * description :
 * 관리 전용 포트(management.server.port)로 들어온 요청인지 확인한다 (게이트웨이용, WebFlux).
 * - 관리 포트는 "직원 전용 출입문"이다. Prometheus 수집·헬스체크만 이 포트로 오고, 외부(로드밸런서·인터넷)에는 열지 않는다.
 * - 관리 포트로 온 요청은 토큰 검사 없이 허용한다. 일반 포트의 관리 경로는 지금처럼 최고관리자 전용이다.
 * - 관리 포트가 따로 없으면(같은 포트) 아무 요청도 해당하지 않는다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-14      Jinhong Min      최초 생성
 * ==============================================
 */
@Component
public class ManagementPortExchangeMatcher implements ServerWebExchangeMatcher, ApplicationListener<WebServerInitializedEvent> {

    /** 관리 서버의 이름 (Spring Boot 가 관리 서버 컨텍스트에 붙이는 namespace) */
    static final String MANAGEMENT_NAMESPACE = "management";

    private volatile int managementPort = -1;

    @Override
    public void onApplicationEvent(WebServerInitializedEvent event) {
        if (MANAGEMENT_NAMESPACE.equals(event.getApplicationContext().getServerNamespace())) {
            managementPort = event.getWebServer().getPort();
        }
    }

    @Override
    public Mono<MatchResult> matches(ServerWebExchange exchange) {
        return isManagementPort(exchange) ? MatchResult.match() : MatchResult.notMatch();
    }

    boolean isManagementPort(ServerWebExchange exchange) {
        int port = managementPort;
        InetSocketAddress local = exchange.getRequest().getLocalAddress();
        return port > 0 && local != null && local.getPort() == port;
    }

    /** 관리 포트 (따로 없으면 -1) */
    public int getManagementPort() {
        return managementPort;
    }
}
