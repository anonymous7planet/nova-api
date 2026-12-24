package com.nova.anonymousplanet.auth.controller.v1;

import com.nova.anonymousplanet.auth.dto.v1.UserAuthDto;
import com.nova.anonymousplanet.auth.handler.RestExceptionHandler;
import com.nova.anonymousplanet.auth.service.TokenService;
import com.nova.anonymousplanet.auth.service.UserAuthService;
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

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 전체 로그아웃은 요청 본문이 아니라 인증된 사용자 정보(UserContext)의 uuid만 사용한다.
 */
class UserAuthControllerTest {

    private final TokenService tokenService = mock(TokenService.class);
    private final UserAuthService userAuthService = mock(UserAuthService.class);
    private final UserAuthController controller = new UserAuthController(userAuthService, tokenService);
    private final MockMvc mockMvc = MockMvcBuilders.standaloneSetup(controller)
            .setControllerAdvice(new RestExceptionHandler())
            .build();

    /** 기기 정보 없이 body 만 보내는 로그인 본문 (header 는 선택) */
    private static final String LOGIN_BODY = """
            {"body": {"email": "user@example.com", "password": "pw"}}
            """;

    @AfterEach
    void clear() {
        UserContext.clear();
    }

    @Test
    @DisplayName("전체 로그아웃은 인증된 사용자 정보의 uuid로 처리한다")
    void logoutAllUsesAuthenticatedUuid() {
        UserContext.setUserInfo(new UserInfo(10L, "my-uuid", UserRoleCode.USER, UserStatusCode.NORMAL, "127.0.0.1"));

        controller.logoutAll();

        verify(tokenService).logoutAll("my-uuid");
    }

    @Test
    @DisplayName("인증된 사용자 정보가 없으면 uuid 없이 넘겨 서비스에서 401로 거절된다")
    void logoutAllWithoutUserContext() {
        controller.logoutAll();

        verify(tokenService).logoutAll(null);
    }

    @Test
    @DisplayName("로그인은 X-Device-Id 헤더의 기기 ID로 처리한다. 본문 header 는 없어도 된다")
    void loginUsesDeviceIdHeader() throws Exception {
        mockMvc.perform(post("/v1/login")
                        .header("X-Device-Id", " device-1 ")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(LOGIN_BODY))
                .andExpect(status().isOk());

        verify(userAuthService).login(new UserAuthDto.LoginRequest("user@example.com", "pw", null), "device-1");
    }

    @Test
    @DisplayName("POST /v1/login/admin/password: 새 비밀번호로 바꾸고 로그인한다. 규칙에 안 맞거나 확인 값이 다르면 400")
    void changeAdminPassword() throws Exception {
        String body = "{\"body\": {\"loginId\": \"planet02\", \"currentPassword\": \"Initial1!\", \"newPassword\": \"%s\", \"newPasswordConfirm\": \"%s\"}}";
        for (String[] invalid : new String[][]{{"short", "short"}, {"NewPassword1!", "NewPassword2!"}}) {
            mockMvc.perform(post("/v1/login/admin/password").header("X-Device-Id", "pc").contentType(MediaType.APPLICATION_JSON)
                    .content(body.formatted(invalid[0], invalid[1]))).andExpect(status().isBadRequest());
        }
        verify(userAuthService, never()).changeAdminPasswordAndLogin(any(), any());

        mockMvc.perform(post("/v1/login/admin/password").header("X-Device-Id", " pc ").contentType(MediaType.APPLICATION_JSON)
                .content(body.formatted("NewPassword1!", "NewPassword1!"))).andExpect(status().isOk());
        verify(userAuthService).changeAdminPasswordAndLogin(
                new UserAuthDto.AdminPasswordChangeRequest("planet02", "Initial1!", "NewPassword1!", "NewPassword1!"), "pc");
    }

    @org.junit.jupiter.params.ParameterizedTest(name = "[{0}]")
    @org.junit.jupiter.params.provider.ValueSource(strings = {"", "abc", "1planet", "admin@nova.test", "plánet01", "planet01 ", "a12345678901234567890"})
    @DisplayName("관리자 아이디 형식이 틀리면 400 (비슷한 글자로 잠금을 피할 수 없게 한다)")
    void loginAdminInvalidId(String loginId) throws Exception {
        mockMvc.perform(post("/v1/login/admin")
                        .header("X-Device-Id", "admin-pc")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"body\": {\"loginId\": \"" + loginId + "\", \"password\": \"pw\"}}"))
                .andExpect(status().isBadRequest());

        verify(userAuthService, never()).loginAdmin(any(), any());
    }

    @Test
    @DisplayName("관리자 로그인은 /v1/login/admin 으로 받고 관리자용 로그인(loginAdmin)으로 처리한다")
    void loginAdmin() throws Exception {
        mockMvc.perform(post("/v1/login/admin")
                        .header("X-Device-Id", " admin-pc ")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"body": {"loginId": "planet01", "password": "pw"}}
                                """))
                .andExpect(status().isOk());

        verify(userAuthService).loginAdmin(new UserAuthDto.AdminLoginRequest("planet01", "pw"), "admin-pc");
        verify(userAuthService, org.mockito.Mockito.never()).login(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());
    }

    @Test
    @DisplayName("본문에 예전처럼 deviceId 를 넣어도 오류 없이 헤더 값을 쓴다")
    void loginPrefersHeaderOverBodyDeviceId() throws Exception {
        mockMvc.perform(post("/v1/login")
                        .header("X-Device-Id", "header-device")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"body": {"email": "user@example.com", "password": "pw", "deviceId": "body-device"}}
                                """))
                .andExpect(status().isOk());

        verify(userAuthService).login(new UserAuthDto.LoginRequest("user@example.com", "pw", "body-device"), "header-device");
    }

    @Test
    @DisplayName("X-Device-Id 헤더가 없으면 400")
    void loginWithoutDeviceIdHeader() throws Exception {
        mockMvc.perform(post("/v1/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(LOGIN_BODY))
                .andExpect(status().isBadRequest());

        verify(userAuthService, never()).login(any(), anyString());
    }

    @Test
    @DisplayName("X-Device-Id 가 비어 있거나 너무 길면 400")
    void loginWithInvalidDeviceIdHeader() throws Exception {
        for (String deviceId : new String[]{" ", "a".repeat(129)}) {
            mockMvc.perform(post("/v1/login")
                            .header("X-Device-Id", deviceId)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(LOGIN_BODY))
                    .andExpect(status().isBadRequest());
        }

        verify(userAuthService, never()).login(any(), anyString());
    }
}
