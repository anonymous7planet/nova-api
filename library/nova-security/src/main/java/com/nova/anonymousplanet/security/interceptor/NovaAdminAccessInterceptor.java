package com.nova.anonymousplanet.security.interceptor;

import com.nova.anonymousplanet.core.constant.error.CommonErrorCode;
import com.nova.anonymousplanet.core.exception.category.ForbiddenException;
import com.nova.anonymousplanet.core.exception.category.UnauthorizedException;
import com.nova.anonymousplanet.security.context.UserContext;
import com.nova.anonymousplanet.security.context.UserInfo;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.security.interceptor
 * fileName : NovaAdminAccessInterceptor
 * author : Jinhong Min
 * date : 2026-12-09
 * description : 관리자 API(/v1/admin/**) 권한 검사
 *               모든 서비스에 자동 적용된다. (NovaSecurityAutoConfiguration에서 등록)
 *               - 로그인 사용자 정보가 없으면 401 (AUTH_UNAUTHORIZED)
 *               - 매니저 이상(SYSTEM·ADMIN·MANAGER)이 아니면 403 (AUTH_FORBIDDEN)
 *               - 분석가(ANALYST)는 통계 조회(GET /v1/admin/statistics/**)만 통과
 *               사용자 정보는 gateway가 access 토큰 검증 후 넘긴 헤더로 NovaSecurityFilter가 채운 UserContext를 쓴다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-09      Jinhong Min      최초 생성
 * ==============================================
 */
@Slf4j
public class NovaAdminAccessInterceptor implements HandlerInterceptor {

    // 서비스 기준 경로 (gateway에서는 /api/{service}/v1/admin/**)
    public static final String ADMIN_PATH_PATTERN = "/v1/admin/**";
    // 분석가에게 조회(GET)를 여는 주소
    private static final String STATISTICS_PATH = "/v1/admin/statistics/";

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        UserInfo userInfo = UserContext.getUserInfo();

        if (userInfo == null) {
            throw new UnauthorizedException(CommonErrorCode.AUTH_UNAUTHORIZED);
        }
        if (!userInfo.isManagerOrAbove() && !(userInfo.isAnalyst() && isStatisticsView(request))) {
            log.warn("관리자 API 접근 거부: 권한 부족 userUuid={}, role={}, path={}",
                    userInfo.userUuid(), userInfo.userRole(), request.getRequestURI());
            throw new ForbiddenException(CommonErrorCode.AUTH_FORBIDDEN);
        }
        return true;
    }

    /** 요청 글자 그대로의 주소는 꾸밀 수 있으므로(예: /statistics/../members), Spring이 실제로 고른 API의 주소로 판단한다 */
    private static boolean isStatisticsView(HttpServletRequest request) {
        return HttpMethod.GET.matches(request.getMethod())
                && String.valueOf(request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE)).startsWith(STATISTICS_PATH);
    }
}
