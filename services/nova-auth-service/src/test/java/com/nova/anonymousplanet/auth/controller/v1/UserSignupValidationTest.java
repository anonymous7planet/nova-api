package com.nova.anonymousplanet.auth.controller.v1;

import com.nova.anonymousplanet.auth.handler.RestExceptionHandler;
import com.nova.anonymousplanet.auth.service.TokenService;
import com.nova.anonymousplanet.auth.service.UserAuthService;
import com.nova.anonymousplanet.sample.constant.BloodTypeCode;
import com.nova.anonymousplanet.sample.constant.EducationLevelCode;
import com.nova.anonymousplanet.core.constant.GenderCode;
import com.nova.anonymousplanet.sample.constant.JobCategoryCode;
import com.nova.anonymousplanet.sample.constant.LoginProviderCode;
import com.nova.anonymousplanet.sample.constant.MbtiCode;
import com.nova.anonymousplanet.sample.constant.ReligionCode;
import com.nova.anonymousplanet.core.constant.YesNoCode;
import com.nova.anonymousplanet.core.util.JsonUtils;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.JacksonJsonHttpMessageConverter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import tools.jackson.databind.json.JsonMapper;

import java.util.HashMap;
import java.util.Map;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 회원가입 요청의 비밀번호 확인 검증 */
class UserSignupValidationTest {

    private static final String MISMATCH = "비밀번호와 비밀번호 확인이 일치하지 않습니다.";

    private final UserAuthService userAuthService = mock(UserAuthService.class);
    private final MockMvc mockMvc = MockMvcBuilders
            .standaloneSetup(new UserAuthController(userAuthService, mock(TokenService.class)))
            .setControllerAdvice(new RestExceptionHandler())
            .setMessageConverters(new JacksonJsonHttpMessageConverter((JsonMapper) JsonUtils.getMapper()))
            .build();

    private ResultActions signup(String passwordConfirm) throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("email", "user@example.com");
        body.put("password", "Password1!");
        body.put("passwordConfirm", passwordConfirm);
        body.put("name", "홍길동");
        body.put("phoneNumber", "01012345678");
        body.put("ci", "test-ci");
        body.put("city", "서울");
        body.put("district", "강남구");
        body.put("birthDate", "1990-01-01");
        body.put("gender", GenderCode.values()[0].getCode());
        body.put("mbti", MbtiCode.values()[0].getCode());
        body.put("bloodType", BloodTypeCode.values()[0].getCode());
        body.put("height", 175.5);
        body.put("educationLevel", EducationLevelCode.values()[0].getCode());
        body.put("elementarySchool", "초");
        body.put("middleSchool", "중");
        body.put("highSchool", "고");
        body.put("jobCategory", JobCategoryCode.values()[0].getCode());
        body.put("jobDetail", "개발자");
        body.put("religion", ReligionCode.values()[0].getCode());
        for (String key : new String[]{"isSmoker", "isDrinker", "isTermsAgreed", "isPrivacyAgreed", "isLocationAgreed", "isMarketingAgreed"}) {
            body.put(key, YesNoCode.values()[0].getCode());
        }
        body.put("loginProvider", LoginProviderCode.values()[0].getCode());
        return mockMvc.perform(post("/v1/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .characterEncoding("UTF-8")
                .content(JsonUtils.toJson(Map.of("body", body))));
    }

    @Test
    @DisplayName("비밀번호 확인이 같으면 가입 처리로 넘어간다")
    void match() throws Exception {
        signup("Password1!").andExpect(status().isOk());

        verify(userAuthService).signup(any());
    }

    @Test
    @DisplayName("비밀번호 확인이 다르면 400이고 가입하지 않는다. 응답에 입력한 비밀번호를 넣지 않는다")
    void mismatch() throws Exception {
        signup("Password2!")
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString(MISMATCH)))
                .andExpect(content().string(not(containsString("Password1!"))))
                .andExpect(content().string(not(containsString("Password2!"))));

        verify(userAuthService, never()).signup(any());
    }

    @Test
    @DisplayName("비밀번호 확인이 비어 있으면 필수 입력 오류만 알려 준다")
    void blank() throws Exception {
        signup("")
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("비밀번호 확인은 필수입니다.")))
                .andExpect(content().string(not(containsString(MISMATCH))));

        verify(userAuthService, never()).signup(any());
    }
}
