package com.nova.anonymousplanet.auth.controller.v1.admin;

import com.nova.anonymousplanet.auth.dto.v1.AdminAccountDto;
import com.nova.anonymousplanet.auth.handler.RestExceptionHandler;
import com.nova.anonymousplanet.auth.service.AdminAccountLimitService;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.security.context.UserContext;
import com.nova.anonymousplanet.security.context.UserInfo;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.controller.v1.admin
 * fileName : AdminAccountLimitControllerTest
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 관리자 인원 제한 조회·변경 API 테스트
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
class AdminAccountLimitControllerTest {

    private final AdminAccountLimitService service = mock(AdminAccountLimitService.class);
    private final MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new AdminAccountLimitController(service))
            .setControllerAdvice(new RestExceptionHandler())
            .build();
    private final UserInfo admin = new UserInfo(1L, "admin", UserRoleCode.SYSTEM, UserStatusCode.NORMAL, "127.0.0.1");

    @BeforeEach
    void login() {
        UserContext.setUserInfo(admin);
    }

    @AfterEach
    void clear() {
        UserContext.clear();
    }

    @Test
    @DisplayName("조회와 변경: 로그인한 관리자를 넘기고, 보내지 않은 항목은 null(제한 없음)이다")
    void getAndUpdate() throws Exception {
        when(service.getLimit(admin)).thenReturn(new AdminAccountDto.LimitResponse(10, 2, null, 5, 1, 1, 3, 0));
        mockMvc.perform(get("/v1/admin/account-limit"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.maxAdmin").value(2))
                .andExpect(jsonPath("$.data.currentManager").value(3));

        update("{\"maxSystem\":1,\"maxAdmin\":0}").andExpect(status().isOk());
        verify(service).updateLimit(admin, new AdminAccountDto.LimitUpdateRequest(1, 0, null, null));
        update("{\"maxSystem\":10,\"maxAnalyst\":0}").andExpect(status().isOk());
        verify(service).updateLimit(admin, new AdminAccountDto.LimitUpdateRequest(10, null, null, 0));
    }

    @Test
    @DisplayName("최고관리자는 1~10명만 되고 비울 수 없으며, 나머지는 음수면 400")
    void invalid() throws Exception {
        for (String body : new String[]{"{}", "{\"maxSystem\":null}", "{\"maxSystem\":0}", "{\"maxSystem\":11}",
                "{\"maxSystem\":1,\"maxAdmin\":-1}", "{\"maxSystem\":1,\"maxManager\":-1}", "{\"maxSystem\":1,\"maxAnalyst\":-1}"}) {
            update(body).andExpect(status().isBadRequest());
        }
        verifyNoInteractions(service);
    }

    private ResultActions update(String body) throws Exception {
        return mockMvc.perform(put("/v1/admin/account-limit").contentType(MediaType.APPLICATION_JSON).content("{\"body\":" + body + "}"));
    }
}
