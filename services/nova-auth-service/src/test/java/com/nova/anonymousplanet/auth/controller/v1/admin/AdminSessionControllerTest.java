package com.nova.anonymousplanet.auth.controller.v1.admin;

import com.nova.anonymousplanet.auth.dto.v1.AdminSessionDto;
import com.nova.anonymousplanet.auth.service.AdminSessionService;
import com.nova.anonymousplanet.core.model.request.NovaRequest;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.security.context.UserContext;
import com.nova.anonymousplanet.security.context.UserInfo;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/**
 * 강제 로그아웃 기록에 남는 관리자 uuid는 인증된 사용자 정보(UserContext)에서 가져온다.
 */
class AdminSessionControllerTest {

    private static final UserInfo ADMIN = new UserInfo(1L, "admin-uuid", UserRoleCode.ADMIN, UserStatusCode.NORMAL, "127.0.0.1");

    private final AdminSessionService service = mock(AdminSessionService.class);
    private final AdminSessionController controller = new AdminSessionController(service);

    @BeforeEach
    void loginAsAdmin() {
        UserContext.setUserInfo(ADMIN);
    }

    @AfterEach
    void clear() {
        UserContext.clear();
    }

    private static NovaRequest<AdminSessionDto.ForceLogoutRequest> request(String reason) {
        return new NovaRequest<>(null, new AdminSessionDto.ForceLogoutRequest(reason));
    }

    @Test
    @DisplayName("모든 기기 강제 로그아웃: 관리자·대상 uuid·사유를 넘긴다")
    void forceLogoutAll() {
        controller.forceLogoutAll("target-uuid", request("계정 도용 의심"));

        verify(service).forceLogoutAll(ADMIN, "target-uuid", "계정 도용 의심");
    }

    @Test
    @DisplayName("특정 기기 강제 로그아웃: 관리자·대상 uuid·deviceId·사유를 넘긴다")
    void forceLogoutDevice() {
        controller.forceLogoutDevice("target-uuid", "device-1", request("분실 신고"));

        verify(service).forceLogoutDevice(ADMIN, "target-uuid", "device-1", "분실 신고");
    }
}
