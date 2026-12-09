package com.nova.anonymousplanet.auth.controller.v1;

import com.nova.anonymousplanet.auth.service.TokenService;
import com.nova.anonymousplanet.auth.service.UserAuthService;
import com.nova.anonymousplanet.security.constant.UserRoleCode;
import com.nova.anonymousplanet.security.constant.UserStatusCode;
import com.nova.anonymousplanet.security.context.UserContext;
import com.nova.anonymousplanet.security.context.UserInfo;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/**
 * 전체 로그아웃은 요청 본문이 아니라 인증된 사용자 정보(UserContext)의 uuid만 사용한다.
 */
class UserAuthControllerTest {

    private final TokenService tokenService = mock(TokenService.class);
    private final UserAuthController controller = new UserAuthController(mock(UserAuthService.class), tokenService);

    @AfterEach
    void clear() {
        UserContext.clear();
    }

    @Test
    @DisplayName("전체 로그아웃은 인증된 사용자 정보의 uuid로 처리한다")
    void logoutAllUsesAuthenticatedUuid() {
        UserContext.setUserInfo(new UserInfo(10L, "my-uuid", UserRoleCode.USER, UserStatusCode.NORMAL, "127.0.0.1"));

        controller.logoutAll();

        verify(tokenService).logoutAll("my-uuid");
    }

    @Test
    @DisplayName("인증된 사용자 정보가 없으면 uuid 없이 넘겨 서비스에서 401로 거절된다")
    void logoutAllWithoutUserContext() {
        controller.logoutAll();

        verify(tokenService).logoutAll(null);
    }
}
