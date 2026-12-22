package com.nova.anonymousplanet.logging.util;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.logging.util
 * fileName : ClientUtils
 * author : Jinhong Min
 * date : 2025-12-08
 * description :
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2025-12-08      Jinhong Min      최초 생성
 * 2026-12-14      Jinhong Min      클라이언트 IP: 게이트웨이가 넣은 X-Client-IP 우선, X-Forwarded-For 등 위조 가능한 헤더는 읽지 않음
 * ==============================================
 */
public class ClientUtils {
    private ClientUtils() {}

    /** 현재 요청의 URI. 요청 밖에서 부르면 null. 현재 사용하는 곳은 없다. 나중에 필요할 때 쓰도록 남겨 둔다. */
    public static String getCurrentRequestUri() {
        try {
            HttpServletRequest request =
                    ((ServletRequestAttributes) RequestContextHolder.currentRequestAttributes())
                            .getRequest();
            return request.getRequestURI();
        } catch (Exception e) {
            return null;
        }
    }

    /** 게이트웨이가 정해서 넣어 주는 클라이언트 IP 헤더 (클라이언트가 보낸 값은 게이트웨이가 지운다) */
    static final String CLIENT_IP_HEADER = "X-Client-IP";

    /**
     * 서비스에서 클라이언트 IP를 구한다.
     * - 게이트웨이가 넣은 X-Client-IP 를 쓴다. 게이트웨이는 믿을 수 있는 프록시 기준으로 IP를 정하고, 클라이언트가 보낸 같은 헤더는 지운다.
     * - 없으면(게이트웨이를 거치지 않은 요청) 실제 접속 IP를 쓴다.
     * - X-Forwarded-For 는 읽지 않는다: 맨 앞 값은 클라이언트가 마음대로 적을 수 있다.
     */
    public static String getClientIp(HttpServletRequest request) {
        if (request == null) {
            return "unknown";
        }
        String fromGateway = request.getHeader(CLIENT_IP_HEADER);
        if (fromGateway != null && !fromGateway.isBlank()) {
            return fromGateway.trim();
        }
        return request.getRemoteAddr();
    }
}
