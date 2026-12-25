package com.nova.anonymousplanet.auth.member.controller.v1;

import com.nova.anonymousplanet.auth.member.service.SignupApprovalService;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.security.context.UserContext;
import com.nova.anonymousplanet.security.context.UserInfo;
import com.nova.anonymousplanet.auth.handler.RestExceptionHandler;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.controller.v1
 * fileName : SignupApprovalControllerTest
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 가입 승인 관리 API 테스트 (입력 검증, 관리자 넘기기)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
class SignupApprovalControllerTest {

    private final SignupApprovalService service = mock(SignupApprovalService.class);
    private final UserInfo manager = new UserInfo(1L, "manager", UserRoleCode.MANAGER, UserStatusCode.NORMAL, "127.0.0.1");
    private final MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new AdminSignupApprovalController(service))
            .setControllerAdvice(new RestExceptionHandler())
            .build();

    @BeforeEach
    void setUp() {
        UserContext.setUserInfo(manager);
    }

    @AfterEach
    void clear() {
        UserContext.clear();
    }

    @Test
    @DisplayName("켜기·끄기 값이 없으면 400")
    void setting() throws Exception {
        send(put("/v1/admin/signup-approval"), "{}", 400);
        verifyNoInteractions(service);

        send(put("/v1/admin/signup-approval"), "{\"required\":true}", 200);
        verify(service).changeSetting(manager, true);
    }

    @Test
    @DisplayName("반려는 사유가 필수(200자까지)이고, 승인·반려에 로그인한 관리자를 넘긴다")
    void approveAndReject() throws Exception {
        send(post("/v1/admin/members/member/reject"), "{\"reason\":\" \"}", 400);
        send(post("/v1/admin/members/member/reject"), "{\"reason\":\"" + "가".repeat(201) + "\"}", 400);
        verifyNoInteractions(service);

        send(post("/v1/admin/members/member/reject"), "{\"reason\":\"" + "가".repeat(200) + "\"}", 200);
        mockMvc.perform(post("/v1/admin/members/member/approve")).andExpect(status().isOk());
        verify(service).reject(manager, "member", "가".repeat(200));
        verify(service).approve(manager, "member");
    }

    private void send(MockHttpServletRequestBuilder request, String body, int expected) throws Exception {
        mockMvc.perform(request.contentType(MediaType.APPLICATION_JSON).content("{\"body\":" + body + "}")).andExpect(status().is(expected));
    }
}
