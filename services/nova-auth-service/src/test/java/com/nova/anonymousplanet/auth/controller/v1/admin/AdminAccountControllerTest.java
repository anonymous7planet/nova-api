package com.nova.anonymousplanet.auth.controller.v1.admin;

import com.nova.anonymousplanet.auth.dto.v1.AccountDto;
import com.nova.anonymousplanet.auth.handler.RestExceptionHandler;
import com.nova.anonymousplanet.auth.service.UserAuthService;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.security.context.UserContext;
import com.nova.anonymousplanet.security.context.UserInfo;
import com.nova.anonymousplanet.security.resolver.NovaUserArgumentResolver;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.controller.v1.admin
 * fileName : AdminAccountControllerTest
 * author : Jinhong Min
 * date : 2026-12-22
 * description : 관리자 본인 탈퇴 API 테스트
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-22      Jinhong Min      최초 생성
 * ==============================================
 */
class AdminAccountControllerTest {

    private final UserAuthService service = mock(UserAuthService.class);
    private final MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new AdminAccountController(service))
            .setControllerAdvice(new RestExceptionHandler())
            .setCustomArgumentResolvers(new NovaUserArgumentResolver())
            .build();

    @AfterEach
    void clear() {
        UserContext.clear();
    }

    @Test
    @DisplayName("POST /v1/admin/me/withdraw: 로그인한 관리자 본인을 탈퇴시킨다")
    void withdraw() throws Exception {
        UserContext.setUserInfo(new UserInfo(1L, "admin-uuid", UserRoleCode.SYSTEM, UserStatusCode.NORMAL, "127.0.0.1"));

        mockMvc.perform(post("/v1/admin/me/withdraw")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"body\": {\"password\": \"Admin1234!\"}}"))
                .andExpect(status().isOk());

        verify(service).withdraw(eq(1L), eq(new AccountDto.WithdrawRequest("Admin1234!", null)));
    }

    @Test
    @DisplayName("비밀번호가 없으면 400이고 탈퇴하지 않는다")
    void requiresPassword() throws Exception {
        UserContext.setUserInfo(new UserInfo(1L, "admin-uuid", UserRoleCode.SYSTEM, UserStatusCode.NORMAL, "127.0.0.1"));

        mockMvc.perform(post("/v1/admin/me/withdraw")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"body\": {}}"))
                .andExpect(status().isBadRequest());

        verify(service, never()).withdraw(any(), any());
    }
}
