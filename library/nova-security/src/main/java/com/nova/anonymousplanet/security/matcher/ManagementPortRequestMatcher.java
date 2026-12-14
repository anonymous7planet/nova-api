package com.nova.anonymousplanet.security.matcher;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.web.server.context.WebServerInitializedEvent;
import org.springframework.context.ApplicationListener;
import org.springframework.security.web.util.matcher.RequestMatcher;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.security.matcher
 * fileName : ManagementPortRequestMatcher
 * author : Jinhong Min
 * date : 2026-12-14
 * description :
 * 관리 전용 포트(management.server.port)로 들어온 요청인지 확인한다.
 * - 관리 포트는 "직원 전용 출입문"이다. 사용자 요청은 게이트웨이(정문)로만 오고, 관리 포트로는 Prometheus·헬스체크만 온다.
 * - 관리 포트로 온 요청은 게이트웨이 시크릿·출처 검사를 건너뛴다. 대신 관리 포트는 외부(로드밸런서·인터넷)에 열지 않는다.
 * - 관리 포트가 따로 없으면(같은 포트) 아무 요청도 해당하지 않는다.
 * - 실제 포트는 관리 서버가 뜰 때 받은 이벤트로 기록한다 (포트 0 = 임의 포트도 처리).
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-14      Jinhong Min      최초 생성
 * ==============================================
 */
public class ManagementPortRequestMatcher implements RequestMatcher, ApplicationListener<WebServerInitializedEvent> {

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
    public boolean matches(HttpServletRequest request) {
        int port = managementPort;
        return port > 0 && request.getLocalPort() == port;
    }

    /** 관리 포트 (따로 없으면 -1) */
    public int getManagementPort() {
        return managementPort;
    }
}
