package com.nova.anonymousplanet.auth.member.controller.v1;

import com.nova.anonymousplanet.auth.member.dto.v1.MemberSignupDto;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.mock.web.MockMultipartFile;
import org.mockito.ArgumentCaptor;
import com.nova.anonymousplanet.security.resolver.NovaUserArgumentResolver;
import com.nova.anonymousplanet.auth.member.service.MemberProfileService;
import com.nova.anonymousplanet.auth.handler.RestExceptionHandler;
import com.nova.anonymousplanet.auth.dto.v1.UserAuthDto;
import com.nova.anonymousplanet.auth.member.service.MemberSignupService;
import com.nova.anonymousplanet.auth.service.UserAuthService;
import com.nova.anonymousplanet.core.constant.GenderCode;
import com.nova.anonymousplanet.core.constant.YesNoCode;
import com.nova.anonymousplanet.core.util.JsonUtils;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;
import org.springframework.boot.validation.MessageInterpolatorFactory;
import com.nova.anonymousplanet.web.locale.NovaLocaleResolver;
import com.nova.anonymousplanet.web.configuration.NovaLocaleAutoConfiguration;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.ParameterizedTest;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.JacksonJsonHttpMessageConverter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import tools.jackson.databind.json.JsonMapper;

import java.util.HashMap;
import java.util.Map;

import static org.mockito.Mockito.times;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 가입 요청 검증: 1단계(비밀번호 확인, 필수 약관 동의, 가입 응답 토큰)와 2단계(프로필 항목) */
class MemberSignupValidationTest {

    private static final String MISMATCH = "비밀번호와 비밀번호 확인이 일치하지 않습니다.";

    private final MemberSignupService memberSignupService = mock(MemberSignupService.class);
    private final MemberProfileService memberProfileService = mock(MemberProfileService.class);
    private final UserAuthService userAuthService = mock(UserAuthService.class);
    private final MockMvc mockMvc = MockMvcBuilders
            .standaloneSetup(new MemberSignupController(memberSignupService, userAuthService), new MemberProfileController(memberProfileService))
            .setCustomArgumentResolvers(new NovaUserArgumentResolver())
            .setControllerAdvice(new RestExceptionHandler())
            .setMessageConverters(new JacksonJsonHttpMessageConverter((JsonMapper) JsonUtils.getMapper()))
            .setValidator(validator())
            .setLocaleResolver(new NovaLocaleResolver())
            .build();

    /** 운영과 같이 검증 문구 키({violation...})를 메시지 파일에서 요청 언어로 찾는 검증기 */
    private static LocalValidatorFactoryBean validator() {
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.setMessageInterpolator(new MessageInterpolatorFactory(new NovaLocaleAutoConfiguration().messageSource()).getObject());
        validator.afterPropertiesSet();
        return validator;
    }

    @ParameterizedTest(name = "{0}: {1}자는 통과, {2}자는 400")
    @CsvSource({
            "name, 50, 51", "ci, 100, 101", "city, 50, 51", "district, 50, 51",
            "loginProvider, 10, 11"
    })
    @DisplayName("가입 요청의 문자열은 정한 길이까지만 받는다 (넘으면 DB 오류 500 대신 400)")
    void maxLength(String field, int max, int over) throws Exception {
        signupWith(Map.of(field, "가".repeat(max))).andExpect(status().isOk());
        signupWith(Map.of(field, "가".repeat(over)))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString(field)));
    }

    @Test
    @DisplayName("이메일은 254자까지 받는다")
    void emailMaxLength() throws Exception {
        String local64 = "a".repeat(64);
        String ok = local64 + "@" + "b".repeat(63) + "." + "c".repeat(63) + "." + "d".repeat(254 - 64 - 1 - 63 - 1 - 63 - 1);
        signupWith(Map.of("email", ok)).andExpect(status().isOk());
        signupWith(Map.of("email", ok + "d"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("이메일은 254자 이하로 입력해주세요.")));
    }

    @Test
    @DisplayName("비밀번호 규칙(@Password)·휴대폰 번호 형식(@PhoneNumber)이 틀리면 400 이다")
    void passwordAndPhoneFormat() throws Exception {
        signupWith(Map.of("password", "password1", "phoneNumber", "010-1234-5678"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("비밀번호는 8~25자 내외이며, 영문 대소문자, 숫자, 특수문자를 각각 포함해야 합니다.")))
                .andExpect(content().string(containsString("올바른 휴대폰 번호 형식이 아닙니다.")));

        verify(memberSignupService, never()).signup(any());
    }

    @Test
    @DisplayName("검증 문구는 요청 언어(Accept-Language)로 나온다")
    void localizedMessage() throws Exception {
        signupWith(Map.of("isTermsAgreed", "N"), "en")
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("You must agree to the terms of service to sign up.")));
        signupWith(Map.of("name", "가".repeat(51)), "ja")
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("氏名は50文字以内で入力してください。")));
    }

    private ResultActions signupWith(Map<String, ?> overrides, String language) throws Exception {
        requestLanguage = language;
        try {
            return signupWith(overrides);
        } finally {
            requestLanguage = null;
        }
    }

    private String requestLanguage;

    private ResultActions signup(String passwordConfirm) throws Exception {
        return signup(passwordConfirm, Map.of());
    }

    /** 약관 값처럼 일부 항목만 바꿔서 보낸다. 값이 null이면 그 항목을 빼고 보낸다 */
    private ResultActions signupWith(Map<String, ?> overrides) throws Exception {
        return signup("Password1!", overrides);
    }

    private ResultActions signup(String passwordConfirm, Map<String, ?> overrides) throws Exception {
        return send("/v1/signup", passwordConfirm, overrides);
    }

    /** 가입 2단계: 프로필 만들기 (multipart). photo 가 null 이면 사진을 빼고 보낸다 */
    private ResultActions createProfile(String nickname, MockMultipartFile photo, String... hobbies) throws Exception {
        var request = MockMvcRequestBuilders.multipart("/v1/members/me/profile");
        if (photo != null) {
            request.file(photo);
        }
        if (nickname != null) {
            request.param("nickname", nickname);
        }
        if (hobbies.length > 0) {
            request.param("hobbies", hobbies);
        }
        return mockMvc.perform(request.header("Accept-Language", "ko"));
    }

    private static final MockMultipartFile PHOTO = new MockMultipartFile("photo", "a.png", "image/png", new byte[]{1});

    @Test
    @DisplayName("프로필 만들기: 닉네임과 사진은 필수고 관심사는 최대 5개까지 골라도 되고 안 골라도 된다")
    void createProfileFields() throws Exception {
        createProfile("별빛여행자", PHOTO).andExpect(status().isOk());
        createProfile("별빛여행자", PHOTO, "TRAVEL", "MOVIE", "MUSIC", "CAFE", "GAME").andExpect(status().isOk());
        ArgumentCaptor<MemberSignupDto.ProfileCreateRequest> request = ArgumentCaptor.forClass(MemberSignupDto.ProfileCreateRequest.class);
        verify(memberProfileService, times(2)).createProfile(any(), request.capture());
        assertThat(request.getValue().nickname()).isEqualTo("별빛여행자");
        assertThat(request.getValue().photo()).isNotNull();
        assertThat(request.getValue().hobbies()).hasSize(5);

        createProfile("별빛여행자", null).andExpect(status().isBadRequest()).andExpect(content().string(containsString("프로필 사진은 필수입니다.")));
        createProfile(null, PHOTO).andExpect(status().isBadRequest()).andExpect(content().string(containsString("nickname")));
        createProfile("별빛여행자", PHOTO, "TRAVEL", "MOVIE", "MUSIC", "CAFE", "GAME", "PET")
                .andExpect(status().isBadRequest()).andExpect(content().string(containsString("관심사는 최대 5개까지 고를 수 있습니다.")));
        createProfile("별빛여행자", PHOTO, "NOPE").andExpect(status().isBadRequest());
        verify(memberProfileService, times(2)).createProfile(any(), any());
    }

    @Test
    @DisplayName("성별은 남성·여성만 받는다 (기타는 400)")
    void genderOtherRejected() throws Exception {
        signupWith(Map.of("gender", "O")).andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("성별은 남성 또는 여성만 선택할 수 있습니다.")));
        verify(memberSignupService, never()).signup(any());
        signupWith(Map.of("gender", "F")).andExpect(status().isOk());
    }

    private ResultActions send(String path, String passwordConfirm, Map<String, ?> overrides) throws Exception {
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
        for (String key : new String[]{"isTermsAgreed", "isPrivacyAgreed", "isLocationAgreed", "isMarketingAgreed"}) {
            body.put(key, YesNoCode.YES.getCode());
        }
        overrides.forEach((key, value) -> {
            if (value == null) {
                body.remove(key);
            } else {
                body.put(key, value);
            }
        });
        return mockMvc.perform(post(path)
                .header("Accept-Language", requestLanguage == null ? "ko" : requestLanguage)
                .header("X-Device-Id", "device-1")
                .contentType(MediaType.APPLICATION_JSON)
                .characterEncoding("UTF-8")
                .content(JsonUtils.toJson(Map.of("body", body))));
    }

    @Test
    @DisplayName("비밀번호 확인이 같으면 가입 처리로 넘어간다")
    void match() throws Exception {
        signup("Password1!").andExpect(status().isOk());

        verify(memberSignupService).signup(any());
    }

    @Test
    @DisplayName("비밀번호 확인이 다르면 400이고 가입하지 않는다. 응답에 입력한 비밀번호를 넣지 않는다")
    void mismatch() throws Exception {
        signup("Password2!")
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString(MISMATCH)))
                .andExpect(content().string(not(containsString("Password1!"))))
                .andExpect(content().string(not(containsString("Password2!"))));

        verify(memberSignupService, never()).signup(any());
    }

    @Test
    @DisplayName("비밀번호 확인이 비어 있으면 필수 입력 오류만 알려 준다")
    void blank() throws Exception {
        signup("")
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("비밀번호 확인은 필수입니다.")))
                .andExpect(content().string(not(containsString(MISMATCH))));

        verify(memberSignupService, never()).signup(any());
    }

    @Test
    @DisplayName("이용약관에 동의하지 않으면(N) 400이고 가입하지 않는다")
    void termsNotAgreed() throws Exception {
        signupWith(Map.of("isTermsAgreed", "N"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("이용약관에 동의해야 가입할 수 있습니다.")));

        verify(memberSignupService, never()).signup(any());
    }

    @Test
    @DisplayName("개인정보 수집에 동의하지 않으면(N) 400이고 가입하지 않는다")
    void privacyNotAgreed() throws Exception {
        signupWith(Map.of("isPrivacyAgreed", "N"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("개인정보 수집·이용에 동의해야 가입할 수 있습니다.")));

        verify(memberSignupService, never()).signup(any());
    }

    @Test
    @DisplayName("위치기반·마케팅은 선택이라 둘 다 N이어도 가입 처리로 넘어간다")
    void optionalNotAgreed() throws Exception {
        signupWith(Map.of("isLocationAgreed", "N", "isMarketingAgreed", "N"))
                .andExpect(status().isOk());

        verify(memberSignupService).signup(any());
    }

    @Test
    @DisplayName("이용약관 값이 비어 있으면 필수 입력 오류만 알려 준다")
    void termsMissing() throws Exception {
        Map<String, String> overrides = new HashMap<>();
        overrides.put("isTermsAgreed", null);

        signupWith(overrides)
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("이용약관 동의는 필수입니다.")))
                .andExpect(content().string(not(containsString("이용약관에 동의해야 가입할 수 있습니다."))));

        verify(memberSignupService, never()).signup(any());
    }

    @ParameterizedTest(name = "{0} 이 없으면 400")
    @CsvSource({"birthDate", "gender", "city", "district", "ci"})
    @DisplayName("생년월일·성별·사는 곳은 계정을 만들 때 받는다")
    void identityRequired(String field) throws Exception {
        Map<String, String> overrides = new HashMap<>();
        overrides.put(field, null);

        signupWith(overrides).andExpect(status().isBadRequest()).andExpect(content().string(containsString(field)));
        verify(memberSignupService, never()).signup(any());
    }

    @Test
    @DisplayName("닉네임은 2자 이상, 한글·영문·숫자만 받는다")
    void nicknameFormat() throws Exception {
        createProfile("가", PHOTO)
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("닉네임은 2~10자로 입력해주세요.")));
        createProfile("별빛 여행!", PHOTO)
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("닉네임은 한글·영문·숫자만 쓸 수 있습니다.")));
        createProfile("Star7별", PHOTO).andExpect(status().isOk());
    }

    @Test
    @DisplayName("가입하면 바로 로그인한 것처럼 토큰을 돌려준다 (가입 저장 뒤, 같은 이메일·기기 ID로)")
    void returnsLoginToken() throws Exception {
        when(userAuthService.loginAfterSignup(anyString(), anyString()))
                .thenReturn(new UserAuthDto.LoginResponse("user@example.com", "홍길동", null, null));

        signupWith(Map.of())
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("\"email\":\"user@example.com\"")))
                .andExpect(content().string(containsString("홍길동")));

        org.mockito.InOrder order = org.mockito.Mockito.inOrder(memberSignupService, userAuthService);
        order.verify(memberSignupService).signup(any());
        order.verify(userAuthService).loginAfterSignup(eq("user@example.com"), eq("device-1"));
    }

    @Test
    @DisplayName("기기 ID 헤더가 없으면 400 이고 가입하지 않는다")
    void deviceIdRequired() throws Exception {
        mockMvc.perform(post("/v1/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtils.toJson(Map.of("body", Map.of()))))
                .andExpect(status().isBadRequest());
        verify(memberSignupService, never()).signup(any());
    }
}
