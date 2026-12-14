package com.nova.anonymousplanet.security.filter;

import com.nova.anonymousplanet.core.constant.LogContextCode;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.core.util.SecretUtils;
import com.nova.anonymousplanet.security.configuration.properties.NovaServiceSecurityProperties;
import com.nova.anonymousplanet.security.context.UserContext;
import com.nova.anonymousplanet.security.context.UserInfo;
import com.nova.anonymousplanet.security.handler.NovaAccessDeniedHandler;
import com.nova.anonymousplanet.security.matcher.ManagementPortRequestMatcher;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.security.filter
 * fileName : NovaSecurityFilter
 * author : Jinhong Min
 * date : 2026-02-02
 * description :
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-02-02      Jinhong Min      최초 생성
 * 2026-12-12      Jinhong Min      권한·상태 Enum을 nova-core 것으로 통일, 헤더 변환을 toRole·toStatus로 분리
 * 2026-12-12      Jinhong Min      시크릿을 고정 시간 비교
 * 2026-12-14      Jinhong Min      시크릿 검사 제외를 헬스체크·Swagger·정적 파일로 축소
 * 2026-12-14      Jinhong Min      관리 전용 포트로 온 요청은 시크릿 검사 제외
 * ==============================================
 */
@Slf4j
@RequiredArgsConstructor
public class NovaSecurityFilter extends OncePerRequestFilter {

    private final String gatewaySecret;
    private final NovaAccessDeniedHandler accessDeniedHandler; // 추가
    private final NovaServiceSecurityProperties novaServiceSecurityProperties;
    private final ManagementPortRequestMatcher managementPortRequestMatcher;



    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        // 헬스체크·Swagger·정적 파일, 관리 전용 포트(내부망)만 시크릿 검사를 건너뛴다. 로그인·공개 API 도 시크릿은 확인한다.
        return managementPortRequestMatcher.matches(request)
                || novaServiceSecurityProperties.isIgnoredPath(request.getRequestURI());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain) throws ServletException, IOException {
        String incomingSecret = request.getHeader(LogContextCode.GATEWAY_SECRET.getHeaderKey());

        // 1. Secret 검증은 여전히 필수 (Gateway든 Feign이든 이게 없으면 차단)
        if (!SecretUtils.matches(gatewaySecret, incomingSecret)) {
            // [수정] sendError 대신 커스텀 핸들러의 로직을 직접 실행
            accessDeniedHandler.handle(request, response,
                    new AccessDeniedException("Invalid Internal Secret"));
            return;
        }

        // 2. 서비스 간 직접 호출 시에는 'X-User-Id'가 없을 수도 있음 (Batch 작업 등)
        // 이럴 경우를 대비해 Null 체크 후 비어있을 때의 처리를 명확히 함
        String userId = request.getHeader(LogContextCode.USER_ID.getHeaderKey());
        String userUuid = request.getHeader(LogContextCode.USER_UUID.getHeaderKey());
        String userRole = request.getHeader(LogContextCode.USER_ROLE.getHeaderKey());
        String userStatus = request.getHeader(LogContextCode.USER_STATUS.getHeaderKey());
        String ipAddress = request.getRemoteAddr();

        try {
            if (userId != null && !userId.isBlank()) {
                UserContext.setUserInfo(new UserInfo(Long.parseLong(userId), userUuid, toRole(userRole), toStatus(userStatus), ipAddress));
            } else {
                // [선택] 서비스 간 시스템 통신일 경우 특정 'SYSTEM' 권한 ID를 부여하거나 비워둠
                log.debug("Internal service call without User context");
            }
            filterChain.doFilter(request, response);
        } finally {
            UserContext.clear();
        }
    }

    /**
     * X-User-Role 헤더 → 권한. 코드(ROLE_USER)와 상수 이름(USER) 모두 받는다. 없거나 모르는 값이면 가장 낮은 권한(USER).
     */
    static UserRoleCode toRole(String value) {
        return Arrays.stream(UserRoleCode.values())
                .filter(role -> role.getCode().equalsIgnoreCase(value) || role.name().equalsIgnoreCase(value))
                .findFirst()
                .orElse(UserRoleCode.USER);
    }

    /**
     * X-User-Status 헤더 → 회원 상태. 없거나 모르는 값이면 null.
     */
    static UserStatusCode toStatus(String value) {
        return Arrays.stream(UserStatusCode.values())
                .filter(status -> status.getCode().equalsIgnoreCase(value))
                .findFirst()
                .orElse(null);
    }
}
