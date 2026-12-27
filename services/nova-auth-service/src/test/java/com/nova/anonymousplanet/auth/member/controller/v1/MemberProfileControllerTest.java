package com.nova.anonymousplanet.auth.member.controller.v1;

import com.nova.anonymousplanet.auth.member.dto.v1.MemberProfileDto;
import com.nova.anonymousplanet.auth.member.service.MemberProfileService;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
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
 * packageName : com.nova.anonymousplanet.auth.member.controller.v1
 * fileName : MemberProfileControllerTest
 * author : Jinhong Min
 * date : 2026-12-22
 * description : 내 정보 보기·프로필 수정 API 테스트 (요청 검증, 로그인 회원)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-22      Jinhong Min      최초 생성
 * ==============================================
 */
class MemberProfileControllerTest {

    private final MemberProfileService service = mock(MemberProfileService.class);
    private final MockMvc mockMvc = mockMvc(new MemberProfileController(service));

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

    static Map<String, Object> validBody() {
        Map<String, Object> body = new HashMap<>();
        body.put("city", "서울");
        body.put("district", "강남구");
        body.put("nickname", "새닉네임");
        body.put("mbti", "INTJ");
        body.put("bloodType", "A+");
        body.put("height", 170.0);
        body.put("educationLevel", com.nova.anonymousplanet.sample.constant.EducationLevelCode.values()[0].getCode());
        body.put("jobCategory", com.nova.anonymousplanet.sample.constant.JobCategoryCode.values()[0].getCode());
        body.put("jobDetail", "디자이너");
        body.put("religion", com.nova.anonymousplanet.sample.constant.ReligionCode.values()[0].getCode());
        body.put("isSmoker", "N");
        body.put("isDrinker", "Y");
        body.put("bodyType", "SLIM");
        body.put("incomeRange", "PRIVATE");
        body.put("maritalStatus", "SINGLE");
        body.put("hasChildren", "N");
        body.put("marriagePlan", "UNDECIDED");
        body.put("siblingOrder", "ONLY");
        body.put("hobbies", List.of("TRAVEL"));
        body.put("introductions", List.of(Map.of("title", "안녕하세요", "content", "반가워요")));
        return body;
    }

    private ResultActions update(Map<String, ?> overrides) throws Exception {
        Map<String, Object> body = validBody();
        overrides.forEach((key, value) -> {
            if (value == null) {
                body.remove(key);
            } else {
                body.put(key, value);
            }
        });
        return mockMvc.perform(put("/v1/members/me/profile")
                .header("Accept-Language", "ko")
                .contentType(MediaType.APPLICATION_JSON)
                .characterEncoding("UTF-8")
                .content(JsonUtils.toJson(Map.of("body", body))));
    }

    @Test
    @DisplayName("GET /v1/members/me: 로그인한 회원의 정보를 준다")
    void getMyInfo() throws Exception {
        mockMvc.perform(get("/v1/members/me")).andExpect(status().isOk());

        verify(service).getMyInfo(7L);
    }

    @Test
    @DisplayName("PUT /v1/members/me/profile: 올바른 요청은 로그인한 회원 것으로 수정한다")
    void update() throws Exception {
        update(Map.of()).andExpect(status().isOk());

        ArgumentCaptor<MemberProfileDto.ProfileUpdateRequest> request = ArgumentCaptor.forClass(MemberProfileDto.ProfileUpdateRequest.class);
        verify(service).updateProfile(eq(7L), request.capture());
        assertThat(request.getValue().nickname()).isEqualTo("새닉네임");
    }

    @ParameterizedTest(name = "{0} 빠짐 → 400")
    @CsvSource({"nickname", "city", "district"})
    @DisplayName("필수 항목이 빠지면 400이고 수정하지 않는다")
    void requiredFields(String field) throws Exception {
        Map<String, Object> overrides = new HashMap<>();
        overrides.put(field, null);
        update(overrides).andExpect(status().isBadRequest()).andExpect(content().string(containsString(field)));

        verify(service, never()).updateProfile(any(), any());
    }

    @Test
    @DisplayName("관심사 6개, 자기소개 4개, 닉네임 형식 오류는 가입과 같은 문구로 400")
    void sameRulesAsSignup() throws Exception {
        update(Map.of("hobbies", List.of("TRAVEL", "MOVIE", "READING", "MUSIC", "COOKING", "GAME"))).andExpect(status().isBadRequest());
        update(Map.of("introductions", List.of(
                Map.of("title", "1", "content", "1"), Map.of("title", "2", "content", "2"),
                Map.of("title", "3", "content", "3"), Map.of("title", "4", "content", "4"))))
                .andExpect(status().isBadRequest());
        update(Map.of("nickname", "공백 닉네임")).andExpect(status().isBadRequest());

        verify(service, never()).updateProfile(any(), any());
    }

    @Test
    @DisplayName("바꿀 수 없는 항목(생년월일·성별·이름)을 보내도 무시된다")
    void ignoresFixedFields() throws Exception {
        update(Map.of("birthDate", "2000-01-01", "gender", "F", "name", "김철수")).andExpect(status().isOk());

        verify(service).updateProfile(eq(7L), any());
    }

    @Test
    @DisplayName("PUT: 닉네임과 사는 곳만 보내도 된다. MBTI·혈액형은 \"모름\"을 고를 수 있다")
    void onlyRequired() throws Exception {
        mockMvc.perform(put("/v1/members/me/profile").contentType(MediaType.APPLICATION_JSON).characterEncoding("UTF-8")
                        .content(JsonUtils.toJson(Map.of("body", Map.of("nickname", "새닉네임", "city", "서울", "district", "강남구", "mbti", "NONE", "bloodType", "UNK")))))
                .andExpect(status().isOk());

        ArgumentCaptor<MemberProfileDto.ProfileUpdateRequest> request = ArgumentCaptor.forClass(MemberProfileDto.ProfileUpdateRequest.class);
        verify(service).updateProfile(eq(7L), request.capture());
        assertThat(request.getValue()).extracting("mbti", "bloodType", "height", "hobbies")
                .containsExactly(com.nova.anonymousplanet.sample.constant.MbtiCode.NONE, com.nova.anonymousplanet.sample.constant.BloodTypeCode.UNKNOWN, null, null);
    }

    @ParameterizedTest(name = "{0}: {1}자는 통과, {2}자는 400")
    @CsvSource({
            "elementarySchool, 100, 101", "middleSchool, 100, 101", "highSchool, 100, 101",
            "university, 100, 101", "major, 100, 101", "jobDetail, 100, 101",
            "smokeType, 50, 51", "drinkingType, 50, 51", "nickname, 10, 11"
    })
    @DisplayName("문자열은 정한 길이까지만 받는다 (넘으면 DB 오류 500 대신 400)")
    void maxLength(String field, int max, int over) throws Exception {
        update(Map.of(field, "가".repeat(max))).andExpect(status().isOk());
        update(Map.of(field, "가".repeat(over))).andExpect(status().isBadRequest()).andExpect(content().string(containsString(field)));
    }

    @Test
    @DisplayName("자기소개는 최대 3개, 제목 100자·내용 1000자까지 받는다")
    void introductions() throws Exception {
        Map<String, String> one = Map.of("title", "제목", "content", "내용");
        update(Map.of("introductions", List.of())).andExpect(status().isOk());
        update(Map.of("introductions", List.of(one, one, one))).andExpect(status().isOk());
        update(Map.of("introductions", List.of(one, one, one, one)))
                .andExpect(status().isBadRequest()).andExpect(content().string(containsString("자기소개는 최대 3개까지 작성할 수 있습니다.")));
        update(Map.of("introductions", List.of(Map.of("title", "가".repeat(100), "content", "가".repeat(1000))))).andExpect(status().isOk());
        update(Map.of("introductions", List.of(Map.of("title", "가".repeat(101), "content", "내용"))))
                .andExpect(status().isBadRequest()).andExpect(content().string(containsString("자기소개 제목은 100자 이하로 입력해주세요.")));
        update(Map.of("introductions", List.of(Map.of("title", "제목", "content", " "))))
                .andExpect(status().isBadRequest()).andExpect(content().string(containsString("자기소개 내용은 필수입니다.")));
    }

    private ResultActions patchProfile(Map<String, ?> body) throws Exception {
        return mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch("/v1/members/me/profile")
                .header("Accept-Language", "ko").contentType(MediaType.APPLICATION_JSON).characterEncoding("UTF-8")
                .content(JsonUtils.toJson(Map.of("body", body))));
    }

    @Test
    @DisplayName("PATCH /v1/members/me/profile: 보낸 묶음만 전달되고, 필수가 아닌 항목은 빼도 된다")
    void patchGroup() throws Exception {
        patchProfile(Map.of("appearance", Map.of("height", 170.5))).andExpect(status().isOk());

        ArgumentCaptor<MemberProfileDto.ProfilePatchRequest> request = ArgumentCaptor.forClass(MemberProfileDto.ProfilePatchRequest.class);
        verify(service).patchProfile(eq(7L), request.capture());
        assertThat(request.getValue().appearance().height()).isEqualByComparingTo("170.5");
        assertThat(request.getValue().appearance().mbti()).isNull();
        assertThat(request.getValue().job()).isNull();
    }

    @Test
    @DisplayName("PATCH: 묶음이 없거나(전체 저장 모양 포함), 묶음 안의 값이 규칙에 맞지 않으면 400")
    void patchValidation() throws Exception {
        patchProfile(Map.of()).andExpect(status().isBadRequest()).andExpect(content().string(containsString("묶음")));
        patchProfile(validBody()).andExpect(status().isBadRequest());
        patchProfile(Map.of("basic", Map.of("nickname", "새닉네임", "city", "서울"))).andExpect(status().isBadRequest());
        patchProfile(Map.of("basic", Map.of("nickname", "공백 닉", "city", "서울", "district", "강남구"))).andExpect(status().isBadRequest());
        patchProfile(Map.of("appearance", Map.of("height", 49.9))).andExpect(status().isBadRequest());
        patchProfile(Map.of("hobby", Map.of("hobbies", List.of("TRAVEL", "MOVIE", "READING", "MUSIC", "COOKING", "GAME")))).andExpect(status().isBadRequest());
        patchProfile(Map.of("introduction", Map.of("introductions", List.of(Map.of("title", " ", "content", "내용"))))).andExpect(status().isBadRequest());
        patchProfile(Map.of("job", Map.of("jobDetail", "가".repeat(101)))).andExpect(status().isBadRequest());

        verify(service, never()).patchProfile(any(), any());
    }
}
