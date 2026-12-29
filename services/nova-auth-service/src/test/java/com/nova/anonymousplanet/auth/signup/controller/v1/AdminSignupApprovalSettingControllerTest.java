package com.nova.anonymousplanet.auth.signup.controller.v1;

import com.nova.anonymousplanet.auth.handler.RestExceptionHandler;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 가입 승인제 켜기·끄기 API (입력 검증, 관리자 넘기기) */
class AdminSignupApprovalSettingControllerTest {

    private final SignupLimitService service = mock(SignupLimitService.class);
    private final UserInfo manager = new UserInfo(1L, "manager", UserRoleCode.MANAGER, UserStatusCode.NORMAL, "127.0.0.1");
    private final MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new AdminSignupApprovalSettingController(service))
            .setControllerAdvice(new RestExceptionHandler())
            .build();

    @AfterEach
    void clear() {
        UserContext.clear();
    }

    @Test
    @DisplayName("켜기·끄기 값이 없으면 400")
    void setting() throws Exception {
        UserContext.setUserInfo(manager);
        send("{}", 400);
        verifyNoInteractions(service);

        send("{\"required\":true}", 200);
        verify(service).changeApprovalRequired(manager, true);
    }

    private void send(String body, int expected) throws Exception {
        mockMvc.perform(put("/v1/admin/signup-approval").contentType(MediaType.APPLICATION_JSON).content("{\"body\":" + body + "}"))
                .andExpect(status().is(expected));
    }
}
