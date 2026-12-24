package com.nova.anonymousplanet.auth.controller.v1.admin;

import com.nova.anonymousplanet.auth.handler.RestExceptionHandler;
import com.nova.anonymousplanet.auth.service.UserAuthService;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.security.context.UserContext;
import com.nova.anonymousplanet.security.context.UserInfo;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.controller.v1.admin
 * fileName : AdminPasswordResetControllerTest
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 관리자 비밀번호 초기화 API 테스트
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
class AdminPasswordResetControllerTest {

    private final UserAuthService service = mock(UserAuthService.class);
    private final MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new AdminPasswordResetController(service))
            .setControllerAdvice(new RestExceptionHandler())
            .build();

    @AfterEach
    void clear() {
        UserContext.clear();
    }

    @Test
    @DisplayName("POST /v1/admin/accounts/{loginId}/password/reset: 로그인한 관리자와 아이디를 넘기고, 응답은 저장하지 않게 한다")
    void reset() throws Exception {
        UserInfo admin = new UserInfo(1L, "admin-uuid", UserRoleCode.SYSTEM, UserStatusCode.NORMAL, "127.0.0.1");
        UserContext.setUserInfo(admin);

        mockMvc.perform(post("/v1/admin/accounts/planet02/password/reset"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"));

        verify(service).resetAdminPassword(admin, "planet02");
    }

    @Test
    @DisplayName("아이디 형식이 틀리면 400")
    void invalidLoginId() throws Exception {
        mockMvc.perform(post("/v1/admin/accounts/ab/password/reset")).andExpect(status().isBadRequest());

        verify(service, never()).resetAdminPassword(any(), any());
    }
}
