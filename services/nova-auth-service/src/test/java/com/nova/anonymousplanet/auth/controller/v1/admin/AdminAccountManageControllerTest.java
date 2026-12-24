package com.nova.anonymousplanet.auth.controller.v1.admin;

import com.nova.anonymousplanet.auth.dto.v1.AdminAccountDto;
import com.nova.anonymousplanet.auth.handler.RestExceptionHandler;
import com.nova.anonymousplanet.auth.service.AdminAccountService;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.security.context.UserContext;
import com.nova.anonymousplanet.security.context.UserInfo;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.controller.v1.admin
 * fileName : AdminAccountManageControllerTest
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 관리자 목록 조회, 사용 중지, 다시 사용 API 테스트
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
class AdminAccountManageControllerTest {

    private final AdminAccountService service = mock(AdminAccountService.class);
    private final MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new AdminAccountManageController(service))
            .setControllerAdvice(new RestExceptionHandler())
            .build();
    private final UserInfo admin = new UserInfo(1L, "admin-uuid", UserRoleCode.SYSTEM, UserStatusCode.NORMAL, "127.0.0.1");

    @BeforeEach
    void login() {
        UserContext.setUserInfo(admin);
    }

    @AfterEach
    void clear() {
        UserContext.clear();
    }

    @Test
    @DisplayName("GET /v1/admin/accounts: 관리자 목록을 코드 값으로 돌려준다")
    void list() throws Exception {
        when(service.getAccounts(admin)).thenReturn(List.of(new AdminAccountDto.AccountResponse(
                "uuid", "planet02", "김매니저", UserRoleCode.MANAGER, UserStatusCode.SUSPENDED, true, null, null)));

        mockMvc.perform(get("/v1/admin/accounts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].loginId").value("planet02"))
                .andExpect(jsonPath("$.data[0].role").value("ROLE_MANAGER"))
                .andExpect(jsonPath("$.data[0].status").value("SUSPENDED"))
                .andExpect(jsonPath("$.data[0].passwordChangeRequired").value(true));
    }

    @Test
    @DisplayName("POST suspend·resume: 로그인한 관리자와 아이디를 넘긴다. 아이디 형식이 틀리면 400")
    void suspendAndResume() throws Exception {
        mockMvc.perform(post("/v1/admin/accounts/planet02/suspend")).andExpect(status().isOk());
        mockMvc.perform(post("/v1/admin/accounts/planet02/resume")).andExpect(status().isOk());
        verify(service).suspend(admin, "planet02");
        verify(service).resume(admin, "planet02");

        mockMvc.perform(post("/v1/admin/accounts/ab/suspend")).andExpect(status().isBadRequest());
        mockMvc.perform(post("/v1/admin/accounts/ab/resume")).andExpect(status().isBadRequest());
        verify(service, never()).suspend(any(), org.mockito.ArgumentMatchers.eq("ab"));
    }

    @Test
    @DisplayName("PUT role: 새 권한을 넘기고, 권한이 없거나 일반 회원 권한이면 400")
    void changeRole() throws Exception {
        role("planet02", "{\"role\":\"ROLE_ANALYST\"}").andExpect(status().isOk());
        verify(service).changeRole(admin, "planet02", UserRoleCode.ANALYST);

        role("planet02", "{}").andExpect(status().isBadRequest());
        role("planet02", "{\"role\":\"ROLE_USER\"}").andExpect(status().isBadRequest());
        role("ab", "{\"role\":\"ROLE_ADMIN\"}").andExpect(status().isBadRequest());
        org.mockito.Mockito.verifyNoMoreInteractions(service);
    }

    private org.springframework.test.web.servlet.ResultActions role(String loginId, String body) throws Exception {
        return mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/v1/admin/accounts/" + loginId + "/role")
                .contentType(org.springframework.http.MediaType.APPLICATION_JSON).content("{\"body\":" + body + "}"));
    }

    @Test
    @DisplayName("DELETE: 로그인한 관리자와 아이디를 넘긴다. 아이디 형식이 틀리면 400")
    void deleteAccount() throws Exception {
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete("/v1/admin/accounts/planet02")).andExpect(status().isOk());
        verify(service).delete(admin, "planet02");
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete("/v1/admin/accounts/ab")).andExpect(status().isBadRequest());
        org.mockito.Mockito.verifyNoMoreInteractions(service);
    }
}
