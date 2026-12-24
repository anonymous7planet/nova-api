package com.nova.anonymousplanet.auth.controller.v1.admin;

import com.nova.anonymousplanet.auth.service.AdminSessionService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 관리자 세션 API 주소 (/v1/admin/users/{userUuid}/sessions/...) */
class AdminSessionControllerUrlTest {

    private static final String BODY = "{\"body\":{\"reason\":\"부정 사용\"}}";

    private final AdminSessionService service = mock(AdminSessionService.class);
    private final MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new AdminSessionController(service)).build();

    @Test
    @DisplayName("세션 조회·전체 강제 로그아웃·기기 강제 로그아웃은 모두 /sessions 아래 주소를 쓴다")
    void sessionUrls() throws Exception {
        mockMvc.perform(get("/v1/admin/users/u-1/sessions")).andExpect(status().isOk());
        mockMvc.perform(post("/v1/admin/users/u-1/sessions/logout").contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isOk());
        mockMvc.perform(post("/v1/admin/users/u-1/sessions/device-1/logout").contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isOk());

        verify(service).getSessions(any(), eq("u-1"));
        verify(service).forceLogoutAll(any(), eq("u-1"), eq("부정 사용"));
        verify(service).forceLogoutDevice(any(), eq("u-1"), eq("device-1"), eq("부정 사용"));
    }

    @Test
    @DisplayName("회원 uuid 는 40자, 기기 ID 는 128자를 넘으면 400 이다")
    void pathLength() throws Exception {
        mockMvc.perform(get("/v1/admin/users/" + "u".repeat(41) + "/sessions")).andExpect(status().isBadRequest());
        mockMvc.perform(post("/v1/admin/users/u-1/sessions/" + "d".repeat(129) + "/logout")
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/v1/admin/users/" + "u".repeat(40) + "/sessions")).andExpect(status().isOk());

        verify(service).getSessions(any(), eq("u".repeat(40)));
        verifyNoMoreInteractions(service);
    }

    @Test
    @DisplayName("예전 전체 강제 로그아웃 주소 /v1/admin/users/{userUuid}/logout 은 더 이상 없다 (404)")
    void oldUrlRemoved() throws Exception {
        mockMvc.perform(post("/v1/admin/users/u-1/logout").contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isNotFound());
    }
}
