package com.nova.anonymousplanet.auth.signup.controller.v1;

import com.nova.anonymousplanet.auth.handler.RestExceptionHandler;
import com.nova.anonymousplanet.auth.signup.dto.v1.SignupLimitDto;
import com.nova.anonymousplanet.auth.signup.service.SignupLimitService;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.security.context.UserContext;
import com.nova.anonymousplanet.security.context.UserInfo;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 가입 인원 제한 API 주소와 요청 검증 */
class SignupLimitControllerTest {

    private final SignupLimitService service = mock(SignupLimitService.class);
    private final MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new SignupLimitController(service), new AdminSignupLimitController(service))
            .setControllerAdvice(new RestExceptionHandler())
            .build();

    @AfterEach
    void clear() {
        UserContext.clear();
    }

    @Test
    @DisplayName("가입 가능 여부는 true/false 만 주고 인원수는 주지 않는다")
    void availability() throws Exception {
        when(service.getAvailability()).thenReturn(new SignupLimitDto.AvailabilityResponse(true, false, true));

        mockMvc.perform(get("/v1/signup/availability"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.maleAvailable").value(true))
                .andExpect(jsonPath("$.data.femaleAvailable").value(false))
                .andExpect(jsonPath("$.data.length()").value(3));
    }

    @Test
    @DisplayName("관리자 변경: 보내지 않은 항목은 null(제한 없음)이고, 바꾼 관리자를 기록에 넘긴다")
    void update() throws Exception {
        UserContext.setUserInfo(new UserInfo(1L, "admin-uuid", UserRoleCode.SYSTEM, UserStatusCode.NORMAL, "127.0.0.1"));

        mockMvc.perform(put("/v1/admin/signup-limit").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"body\": {\"maxMale\": 50, \"maxFemale\": 0}}"))
                .andExpect(status().isOk());

        verify(service).updateLimit(new UserInfo(1L, "admin-uuid", UserRoleCode.SYSTEM, UserStatusCode.NORMAL, "127.0.0.1"), new SignupLimitDto.UpdateRequest(50, 0, null));
    }

    @Test
    @DisplayName("조회는 최고관리자만: 관리자·매니저는 403")
    void viewSuperAdminOnly() throws Exception {
        for (UserRoleCode role : new UserRoleCode[]{UserRoleCode.ADMIN, UserRoleCode.MANAGER}) {
            UserContext.setUserInfo(new UserInfo(1L, "admin-uuid", role, UserStatusCode.NORMAL, "127.0.0.1"));
            mockMvc.perform(get("/v1/admin/signup-limit")).andExpect(status().isForbidden());
        }
        verifyNoInteractions(service);

        UserContext.setUserInfo(new UserInfo(1L, "admin-uuid", UserRoleCode.SYSTEM, UserStatusCode.NORMAL, "127.0.0.1"));
        mockMvc.perform(get("/v1/admin/signup-limit")).andExpect(status().isOk());
    }

    @Test
    @DisplayName("음수는 400")
    void negative() throws Exception {
        mockMvc.perform(put("/v1/admin/signup-limit").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"body\": {\"maxDaily\": -1}}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(service);
    }
}
