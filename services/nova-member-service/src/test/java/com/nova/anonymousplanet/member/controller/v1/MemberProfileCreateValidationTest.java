package com.nova.anonymousplanet.member.controller.v1;

import com.nova.anonymousplanet.member.handler.RestExceptionHandler;
import com.nova.anonymousplanet.member.dto.v1.MemberProfileDto;
import com.nova.anonymousplanet.member.service.MemberProfileService;
import com.nova.anonymousplanet.core.util.JsonUtils;
import com.nova.anonymousplanet.security.resolver.NovaUserArgumentResolver;
import com.nova.anonymousplanet.web.configuration.NovaLocaleAutoConfiguration;
import com.nova.anonymousplanet.web.locale.NovaLocaleResolver;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.validation.MessageInterpolatorFactory;
import org.springframework.http.converter.json.JacksonJsonHttpMessageConverter;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 가입 2단계(프로필 만들기) 요청 검증. 1단계는 SignupValidationTest */
class MemberProfileCreateValidationTest {

    private final MemberProfileService memberProfileService = mock(MemberProfileService.class);
    private final MockMvc mockMvc = MockMvcBuilders
            .standaloneSetup(new MemberProfileController(memberProfileService))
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

    /** 가입 2단계: 프로필 만들기 (multipart). photo 가 null 이면 사진을 빼고 보낸다 */
    private ResultActions createProfile(String nickname, MockMultipartFile photo, String... hobbies) throws Exception {
        var request = MockMvcRequestBuilders.multipart("/v1/members/me/profile");
        if (photo != null) {
            request.file(photo).file(photo).file(photo);
        }
        if (nickname != null) {
            request.param("nickname", nickname);
        }
        if (hobbies.length > 0) {
            request.param("hobbies", hobbies);
        }
        return mockMvc.perform(request.header("Accept-Language", "ko"));
    }

    private static final MockMultipartFile PHOTO = new MockMultipartFile("photos", "a.png", "image/png", new byte[]{1});

    @Test
    @DisplayName("프로필 만들기: 닉네임과 사진은 필수고 관심사는 최대 5개까지 골라도 되고 안 골라도 된다")
    void createProfileFields() throws Exception {
        createProfile("별빛여행자", PHOTO).andExpect(status().isOk());
        createProfile("별빛여행자", PHOTO, "TRAVEL", "MOVIE", "MUSIC", "CAFE", "GAME").andExpect(status().isOk());
        ArgumentCaptor<MemberProfileDto.ProfileCreateRequest> request = ArgumentCaptor.forClass(MemberProfileDto.ProfileCreateRequest.class);
        verify(memberProfileService, times(2)).createProfile(any(), request.capture());
        assertThat(request.getValue().nickname()).isEqualTo("별빛여행자");
        assertThat(request.getValue().photos()).hasSize(3);
        assertThat(request.getValue().hobbies()).hasSize(5);

        createProfile("별빛여행자", null).andExpect(status().isBadRequest()).andExpect(content().string(containsString("프로필 사진은 3~5장을 올려 주세요.")));
        mockMvc.perform(MockMvcRequestBuilders.multipart("/v1/members/me/profile").file(PHOTO).file(PHOTO)
                .param("nickname", "별빛여행자").header("Accept-Language", "ko"))
                .andExpect(status().isBadRequest()).andExpect(content().string(containsString("프로필 사진은 3~5장을 올려 주세요.")));
        createProfile(null, PHOTO).andExpect(status().isBadRequest()).andExpect(content().string(containsString("nickname")));
        createProfile("별빛여행자", PHOTO, "TRAVEL", "MOVIE", "MUSIC", "CAFE", "GAME", "PET")
                .andExpect(status().isBadRequest()).andExpect(content().string(containsString("관심사는 최대 5개까지 고를 수 있습니다.")));
        createProfile("별빛여행자", PHOTO, "NOPE").andExpect(status().isBadRequest());
        verify(memberProfileService, times(2)).createProfile(any(), any());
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
}
