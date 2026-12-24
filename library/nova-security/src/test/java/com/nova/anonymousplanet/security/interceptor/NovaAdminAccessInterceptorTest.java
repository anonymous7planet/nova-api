package com.nova.anonymousplanet.security.interceptor;

import com.nova.anonymousplanet.core.constant.error.CommonErrorCode;
import com.nova.anonymousplanet.core.exception.category.ForbiddenException;
import com.nova.anonymousplanet.core.exception.category.UnauthorizedException;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.security.context.UserContext;
import com.nova.anonymousplanet.security.context.UserInfo;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 관리자 API(/v1/admin/**) 권한 검사: ADMIN·MANAGER만 통과
 */
class NovaAdminAccessInterceptorTest {

    private final NovaAdminAccessInterceptor interceptor = new NovaAdminAccessInterceptor();
    private final MockHttpServletRequest request = new MockHttpServletRequest("POST", "/v1/admin/users/u-1/sessions/logout");
    private final MockHttpServletResponse response = new MockHttpServletResponse();

    @AfterEach
    void clear() {
        UserContext.clear();
    }

    private static void login(UserRoleCode role) {
        UserContext.setUserInfo(new UserInfo(1L, "uuid-" + role, role, UserStatusCode.NORMAL, "127.0.0.1"));
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(value = UserRoleCode.class, names = {"SYSTEM", "ADMIN", "MANAGER"})
    @DisplayName("매니저 이상(SYSTEM·ADMIN·MANAGER)은 통과한다")
    void adminPasses(UserRoleCode role) {
        login(role);

        assertTrue(interceptor.preHandle(request, response, new Object()));
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(value = UserRoleCode.class, names = {"USER", "ANALYST"})
    @DisplayName("분석가와 일반 회원은 403(AUTH_FORBIDDEN)")
    void nonAdminForbidden(UserRoleCode role) {
        login(role);

        ForbiddenException e = assertThrows(ForbiddenException.class, () -> interceptor.preHandle(request, response, new Object()));
        assertEquals(CommonErrorCode.AUTH_FORBIDDEN, e.getErrorCode());
    }

    @Test
    @DisplayName("로그인 사용자 정보가 없으면 401(AUTH_UNAUTHORIZED)")
    void noUserUnauthorized() {
        UnauthorizedException e = assertThrows(UnauthorizedException.class, () -> interceptor.preHandle(request, response, new Object()));
        assertEquals(CommonErrorCode.AUTH_UNAUTHORIZED, e.getErrorCode());
    }

    @Test
    @DisplayName("적용 경로는 서비스 기준 /v1/admin/** 이다")
    void pathPattern() {
        assertEquals("/v1/admin/**", NovaAdminAccessInterceptor.ADMIN_PATH_PATTERN);
    }
}
