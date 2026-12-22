package com.nova.anonymousplanet.auth.controller.v1;

import com.nova.anonymousplanet.auth.dto.v1.AccountDto;
import com.nova.anonymousplanet.auth.service.UserAuthService;
import org.mockito.ArgumentCaptor;
import static org.assertj.core.api.Assertions.assertThat;

import com.nova.anonymousplanet.auth.handler.RestExceptionHandler;
import com.nova.anonymousplanet.core.util.JsonUtils;
import com.nova.anonymousplanet.security.context.UserContext;
import com.nova.anonymousplanet.security.context.UserInfo;
import com.nova.anonymousplanet.security.resolver.NovaUserArgumentResolver;
import com.nova.anonymousplanet.web.configuration.NovaLocaleAutoConfiguration;
import com.nova.anonymousplanet.web.locale.NovaLocaleResolver;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.validation.MessageInterpolatorFactory;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.JacksonJsonHttpMessageConverter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;
import tools.jackson.databind.json.JsonMapper;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.controller.v1
 * fileName : AccountControllerTest
 * author : Jinhong Min
 * date : 2026-12-22
 * description : 내 계정 API 테스트 (비밀번호 변경·선택 약관 동의 요청 검증)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-22      Jinhong Min      최초 생성
 * ==============================================
 */
class AccountControllerTest {

    private final UserAuthService service = mock(UserAuthService.class);
    private final MockMvc mockMvc = mockMvc(new AccountController(service));

    private MockMvc mockMvc(Object controller) {
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.setMessageInterpolator(new MessageInterpolatorFactory(new NovaLocaleAutoConfiguration().messageSource()).getObject());
        validator.afterPropertiesSet();
        return MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new RestExceptionHandler())
                .setCustomArgumentResolvers(new NovaUserArgumentResolver())
                .setMessageConverters(new JacksonJsonHttpMessageConverter((JsonMapper) JsonUtils.getMapper()))
                .setValidator(validator)
                .setLocaleResolver(new NovaLocaleResolver())
                .build();
    }

    @BeforeEach
    void login() {
        UserContext.setUserInfo(new UserInfo(7L, "uuid-7", null, null, "127.0.0.1"));
    }

    @AfterEach
    void logout() {
        UserContext.clear();
    }

    private ResultActions changePassword(String current, String next, String confirm, String deviceId) throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("currentPassword", current);
        body.put("newPassword", next);
        body.put("newPasswordConfirm", confirm);
        var request = put("/v1/members/me/password")
                .header("Accept-Language", "ko")
                .contentType(MediaType.APPLICATION_JSON)
                .characterEncoding("UTF-8")
                .content(JsonUtils.toJson(Map.of("body", body)));
        if (deviceId != null) {
            request.header("X-Device-Id", deviceId);
        }
        return mockMvc.perform(request);
    }

    @Test
    @DisplayName("올바른 요청은 로그인한 회원·기기(앞뒤 공백 제거)로 비밀번호를 바꾼다")
    void changePassword() throws Exception {
        changePassword("Password1!", "NewPassword1!", "NewPassword1!", " phone ").andExpect(status().isOk());

        ArgumentCaptor<AccountDto.PasswordChangeRequest> request = ArgumentCaptor.forClass(AccountDto.PasswordChangeRequest.class);
        verify(service).changePassword(eq(7L), request.capture(), eq("phone"));
        assertThat(request.getValue().newPassword()).isEqualTo("NewPassword1!");
    }

    @Test
    @DisplayName("새 비밀번호 확인이 다르면 400이고, 응답에 비밀번호를 넣지 않는다")
    void confirmMismatch() throws Exception {
        changePassword("Password1!", "NewPassword1!", "NewPassword2!", "phone")
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("비밀번호와 비밀번호 확인이 일치하지 않습니다.")))
                .andExpect(content().string(not(containsString("NewPassword"))));

        verify(service, never()).changePassword(any(), any(), any());
    }

    @Test
    @DisplayName("새 비밀번호가 규칙에 맞지 않거나, 지금 비밀번호가 비었거나, 기기 ID가 없으면 400")
    void invalidRequests() throws Exception {
        changePassword("Password1!", "short", "short", "phone").andExpect(status().isBadRequest());
        changePassword("", "NewPassword1!", "NewPassword1!", "phone")
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("지금 비밀번호를 입력해 주세요.")));
        changePassword("Password1!", "NewPassword1!", "NewPassword1!", null).andExpect(status().isBadRequest());

        verify(service, never()).changePassword(any(), any(), any());
    }

    private ResultActions withdraw(Map<String, ?> body) throws Exception {
        return mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/v1/members/me/withdraw")
                .header("Accept-Language", "ko")
                .contentType(MediaType.APPLICATION_JSON)
                .characterEncoding("UTF-8")
                .content(JsonUtils.toJson(Map.of("body", body))));
    }

    @Test
    @DisplayName("탈퇴: 비밀번호와 사유(선택)로 로그인한 회원을 탈퇴시킨다")
    void withdraw() throws Exception {
        withdraw(Map.of("password", "Password1!", "reason", "좋은 인연을 만났어요")).andExpect(status().isOk());
        withdraw(Map.of("password", "Password1!")).andExpect(status().isOk());

        ArgumentCaptor<AccountDto.WithdrawRequest> request = ArgumentCaptor.forClass(AccountDto.WithdrawRequest.class);
        verify(service, org.mockito.Mockito.times(2)).withdraw(eq(7L), request.capture());
        assertThat(request.getAllValues()).extracting(AccountDto.WithdrawRequest::reason).containsExactly("좋은 인연을 만났어요", null);
    }

    @Test
    @DisplayName("탈퇴: 비밀번호가 없거나 사유가 200자를 넘으면 400이고 탈퇴하지 않는다")
    void withdrawInvalid() throws Exception {
        withdraw(Map.of("reason", "그냥")).andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("지금 비밀번호를 입력해 주세요.")));
        withdraw(Map.of("password", "Password1!", "reason", "가".repeat(201))).andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("탈퇴 사유는 200자 이하로 입력해 주세요.")));

        verify(service, never()).withdraw(any(), any());
    }

    @Test
    @DisplayName("선택 약관 동의: 값이 있으면 바꾸고, 빠지면 400")
    void agreements() throws Exception {
        mockMvc.perform(put("/v1/members/me/agreements")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtils.toJson(Map.of("body", Map.of("isLocationAgreed", "Y", "isMarketingAgreed", "N")))))
                .andExpect(status().isOk());
        verify(service).updateAgreements(eq(7L), any());

        mockMvc.perform(put("/v1/members/me/agreements")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtils.toJson(Map.of("body", Map.of("isLocationAgreed", "Y")))))
                .andExpect(status().isBadRequest());
    }
}
