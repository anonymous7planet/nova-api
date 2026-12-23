package com.nova.anonymousplanet.auth.controller.v1;

import com.nova.anonymousplanet.auth.dto.v1.PasswordResetDto;
import com.nova.anonymousplanet.auth.exception.verification.VerificationRequestLimitException;
import com.nova.anonymousplanet.auth.handler.RestExceptionHandler;
import com.nova.anonymousplanet.auth.service.PasswordResetService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 비밀번호 찾기 API 주소와 요청 검증 */
class PasswordResetControllerTest {

    private final PasswordResetService service = mock(PasswordResetService.class);
    private final MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new PasswordResetController(service))
            .setControllerAdvice(new RestExceptionHandler())
            .build();

    private ResultActions send(String path, String body) throws Exception {
        return mockMvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content("{\"body\": " + body + "}"));
    }

    private static String resetBody(String code, String password, String confirm) {
        return """
                {"email": "user@example.com", "code": "%s", "newPassword": "%s", "newPasswordConfirm": "%s"}
                """.formatted(code, password, confirm);
    }

    @Test
    @DisplayName("인증번호 요청")
    void requestCode() throws Exception {
        send("/v1/password/reset/code", "{\"email\": \"user@example.com\"}").andExpect(status().isOk());

        verify(service).requestCode(new PasswordResetDto.CodeRequest("user@example.com"));
    }

    @Test
    @DisplayName("요청이 너무 잦으면 429(AUTH-429-01)")
    void tooManyRequests() throws Exception {
        doThrow(new VerificationRequestLimitException()).when(service).requestCode(any());

        send("/v1/password/reset/code", "{\"email\": \"user@example.com\"}")
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.error.code").value("AUTH-429-01"));
    }

    @Test
    @DisplayName("이메일 형식이 아니면 400")
    void invalidEmail() throws Exception {
        send("/v1/password/reset/code", "{\"email\": \"not-email\"}").andExpect(status().isBadRequest());

        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("새 비밀번호 저장")
    void reset() throws Exception {
        send("/v1/password/reset", resetBody("012345", "NewPassword1!", "NewPassword1!")).andExpect(status().isOk());

        verify(service).reset(new PasswordResetDto.ResetRequest("user@example.com", "012345", "NewPassword1!", "NewPassword1!"));
    }

    @ParameterizedTest
    @CsvSource({
            "12345, NewPassword1!, NewPassword1!",
            "1234567, NewPassword1!, NewPassword1!",
            "12345a, NewPassword1!, NewPassword1!",
            "123456, weak, weak",
            "123456, NewPassword1!, Different1!"
    })
    @DisplayName("번호가 숫자 6자리가 아니거나, 비밀번호가 규칙·확인 값과 맞지 않으면 400")
    void invalidReset(String code, String password, String confirm) throws Exception {
        send("/v1/password/reset", resetBody(code, password, confirm)).andExpect(status().isBadRequest());

        verifyNoInteractions(service);
    }
}
