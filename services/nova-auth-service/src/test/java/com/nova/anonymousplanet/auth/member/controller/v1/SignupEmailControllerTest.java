package com.nova.anonymousplanet.auth.member.controller.v1;

import com.nova.anonymousplanet.auth.handler.RestExceptionHandler;
import com.nova.anonymousplanet.auth.member.service.SignupEmailService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 가입 이메일 인증 API 주소와 요청 검증 */
class SignupEmailControllerTest {

    private final SignupEmailService service = mock(SignupEmailService.class);
    private final MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new SignupEmailController(service))
            .setControllerAdvice(new RestExceptionHandler())
            .build();

    private ResultActions send(String path, String body) throws Exception {
        return mockMvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content("{\"body\": " + body + "}"));
    }

    @Test
    @DisplayName("인증번호 요청")
    void requestCode() throws Exception {
        send("/v1/signup/email/code", "{\"email\": \"user@example.com\"}").andExpect(status().isOk());

        verify(service).requestCode("user@example.com");
    }

    @Test
    @DisplayName("이메일 형식이 아니면 400")
    void invalidEmail() throws Exception {
        send("/v1/signup/email/code", "{\"email\": \"not-email\"}").andExpect(status().isBadRequest());

        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("번호를 확인하면 응답에 확인증이 있다")
    void verifyCode() throws Exception {
        when(service.verify("user@example.com", "012345")).thenReturn("ticket");

        send("/v1/signup/email/verify", "{\"email\": \"user@example.com\", \"code\": \"012345\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.emailVerificationToken").value("ticket"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "12345", "1234567", "12345a"})
    @DisplayName("번호가 숫자 6자리가 아니면 400")
    void invalidCode(String code) throws Exception {
        send("/v1/signup/email/verify", "{\"email\": \"user@example.com\", \"code\": \"" + code + "\"}")
                .andExpect(status().isBadRequest());

        verifyNoInteractions(service);
    }
}
