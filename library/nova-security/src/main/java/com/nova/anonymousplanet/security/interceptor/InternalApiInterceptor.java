package com.nova.anonymousplanet.security.interceptor;

import com.nova.anonymousplanet.core.constant.LogContextCode;
import com.nova.anonymousplanet.core.constant.error.CommonErrorCode;
import com.nova.anonymousplanet.core.exception.category.ForbiddenException;
import com.nova.anonymousplanet.security.provider.GatewayIpProvider;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.security.interceptor
 * fileName : InternalApiInterceptor
 * author : Jinhong Min
 * date : 2026-12-28
 * description : 서비스끼리만 쓰는 API(/internal/**)를 다른 서비스가 직접 부른 요청만 허용한다.
 * 게이트웨이가 넘긴 요청은 밖에서 온 것이므로 막는다. 게이트웨이도 이 주소를 막으므로(ServiceManagementBlockFilter) 두 번 확인하는 셈이다.
 * 시크릿과 출처 IP 는 앞의 NovaSecurityFilter·TrustedSourceVerifier 가 이미 확인했다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-28      Jinhong Min      최초 생성
 * ==============================================
 */
@Slf4j
public class InternalApiInterceptor implements HandlerInterceptor {

    public static final String INTERNAL_PATH_PATTERN = "/internal/**";

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String caller = request.getHeader(LogContextCode.SERVICE_NAME.getHeaderKey());
        if (caller == null || caller.isBlank() || GatewayIpProvider.GATEWAY_SERVICE_ID.equalsIgnoreCase(caller.trim())) {
            log.warn("내부 API 접근 거부: 서비스가 직접 부른 요청이 아님 caller={}, path={}", caller, request.getRequestURI());
            throw new ForbiddenException(CommonErrorCode.AUTH_FORBIDDEN);
        }
        return true;
    }
}
