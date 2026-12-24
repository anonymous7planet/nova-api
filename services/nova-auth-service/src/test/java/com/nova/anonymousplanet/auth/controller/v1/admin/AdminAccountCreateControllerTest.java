package com.nova.anonymousplanet.auth.controller.v1.admin;

import com.nova.anonymousplanet.auth.dto.v1.AdminAccountDto;
import com.nova.anonymousplanet.auth.handler.RestExceptionHandler;
import com.nova.anonymousplanet.auth.service.UserAuthService;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.security.context.UserContext;
import com.nova.anonymousplanet.security.context.UserInfo;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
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
 * fileName : AdminAccountCreateControllerTest
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 관리자 계정 추가 API 테스트
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
class AdminAccountCreateControllerTest {

    private final UserAuthService service = mock(UserAuthService.class);
    private final MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new AdminAccountCreateController(service))
            .setControllerAdvice(new RestExceptionHandler())
            .build();

    @AfterEach
    void clear() {
        UserContext.clear();
    }

    @Test
    @DisplayName("POST /v1/admin/accounts: 로그인한 관리자 정보와 요청을 넘기고, 응답은 저장하지 않게 한다 (아이디는 선택)")
    void create() throws Exception {
        UserInfo admin = new UserInfo(1L, "admin-uuid", UserRoleCode.ADMIN, UserStatusCode.NORMAL, "127.0.0.1");
        UserContext.setUserInfo(admin);

        mockMvc.perform(post("/v1/admin/accounts").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"body\": {\"name\": \"김매니저\", \"role\": \"ROLE_MANAGER\"}}"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"));

        verify(service).createAdmin(admin, new AdminAccountDto.CreateRequest(null, "김매니저", UserRoleCode.MANAGER));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"loginId\": \"a@b.com\", \"name\": \"이름\", \"role\": \"ROLE_MANAGER\"}",
            "{\"loginId\": \"planet02\", \"role\": \"ROLE_MANAGER\"}",
            "{\"loginId\": \"planet02\", \"name\": \"이름\"}",
            "{\"loginId\": \"planet02\", \"name\": \"이름\", \"role\": \"ROLE_USER\"}",
            "{\"loginId\": \"planet02\", \"name\": \"이름\", \"role\": \"ROLE_SYSTEM\"}"})
    @DisplayName("아이디 형식이 틀리거나, 이름·권한이 없거나, 관리자 권한이 아니면 400")
    void invalid(String body) throws Exception {
        mockMvc.perform(post("/v1/admin/accounts").contentType(MediaType.APPLICATION_JSON).content("{\"body\": " + body + "}"))
                .andExpect(status().isBadRequest());

        verify(service, never()).createAdmin(any(), any());
    }
}
