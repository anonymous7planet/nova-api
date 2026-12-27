package com.nova.anonymousplanet.auth.member.service;

import com.nova.anonymousplanet.auth.member.dto.v1.PreferenceDto;
import com.nova.anonymousplanet.auth.member.entity.UserIdealEntity;
import com.nova.anonymousplanet.auth.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.auth.member.repository.UserIdealRepository;
import com.nova.anonymousplanet.auth.member.repository.UserProfileRepository;
import com.nova.anonymousplanet.auth.exception.user.UserNotFoundException;
import com.nova.anonymousplanet.core.constant.YesNoCode;
import com.nova.anonymousplanet.sample.constant.BloodTypeCode;
import com.nova.anonymousplanet.sample.constant.BodyTypeCode;
import com.nova.anonymousplanet.sample.constant.EducationLevelCode;
import com.nova.anonymousplanet.sample.constant.HobbyCode;
import com.nova.anonymousplanet.sample.constant.IncomeRangeCode;
import com.nova.anonymousplanet.sample.constant.JobCategoryCode;
import com.nova.anonymousplanet.sample.constant.MaritalStatusCode;
import com.nova.anonymousplanet.sample.constant.MarriagePlanCode;
import com.nova.anonymousplanet.sample.constant.MbtiCode;
import com.nova.anonymousplanet.sample.constant.ReligionCode;
import com.nova.anonymousplanet.sample.constant.ServiceModeCode;
import com.nova.anonymousplanet.sample.constant.SiblingOrderCode;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.service
 * fileName : PreferenceServiceTest
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 이상형 조회·변경과 입력 규칙 테스트
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
class PreferenceServiceTest {

    private static final Validator VALIDATOR = Validation.buildDefaultValidatorFactory().getValidator();
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final UserIdealRepository ideals = mock(UserIdealRepository.class);
    private final UserProfileRepository profiles = mock(UserProfileRepository.class);
    private final PreferenceService service = new PreferenceService(ideals, profiles);

    private static PreferenceDto.Preference parse(String json) {
        return JSON.readValue(json, PreferenceDto.Preference.class);
    }

    @Test
    @DisplayName("정하지 않은 회원은 모든 조건이 비어 있다")
    void none() {
        assertThat(service.get(1L)).isEqualTo(parse("{}")).isEqualTo(PreferenceDto.Preference.NONE);
    }

    @Test
    @DisplayName("같은 값은 한 번만 저장하고, 비워서 보내면 모두 지운다")
    void update() {
        when(profiles.findForUpdate(1L)).thenReturn(Optional.of(mock(UserProfileEntity.class)));
        when(ideals.findById(1L)).thenReturn(Optional.of(UserIdealEntity.create(1L, PreferenceDto.Preference.NONE)));
        when(ideals.save(any())).thenAnswer(call -> call.getArgument(0));

        PreferenceDto.Preference saved = service.update(1L, parse("""
                {"cities": ["경기도", " 경기도 ", "서울특별시"], "mbtis": ["INFP", "INFP"], "smoker": "N"}"""));
        assertThat(saved.cities()).containsExactly("경기도", "서울특별시");
        assertThat(saved.mbtis()).containsExactly(MbtiCode.INFP);
        assertThat(service.update(1L, parse("{}"))).isEqualTo(PreferenceDto.Preference.NONE);
    }

    @Test
    @DisplayName("프로필이 없는 계정(관리자)은 404")
    void noProfile() {
        assertThatThrownBy(() -> service.update(1L, PreferenceDto.Preference.NONE)).isInstanceOf(UserNotFoundException.class);
        verify(ideals, never()).save(any());
    }

    @Test
    @DisplayName("모든 코드를 다 골라도 DB 칸에 들어가고, 저장한 JSON 을 그대로 되돌린다")
    void fitsColumn() {
        String longCity = "가".repeat(48);
        PreferenceDto.Preference all = new PreferenceDto.Preference(19, 99, 50, 250, List.of(longCity + "1", longCity + "2", longCity + "3"),
                List.of(MbtiCode.values()), List.of(BloodTypeCode.values()), List.of(EducationLevelCode.values()), List.of(JobCategoryCode.values()),
                List.of(ReligionCode.values()), List.of(BodyTypeCode.values()), List.of(IncomeRangeCode.values()), List.of(MaritalStatusCode.values()),
                List.of(MarriagePlanCode.values()), List.of(SiblingOrderCode.values()), List.of(HobbyCode.values()), YesNoCode.NO, YesNoCode.NO, YesNoCode.NO);
        assertThat(VALIDATOR.validate(all)).isEmpty();
        String json = JSON.writeValueAsString(all);
        assertThat(json).hasSizeLessThan(4000).doesNotContain("Ordered");
        assertThat(parse(json)).isEqualTo(all);
    }

    @ParameterizedTest
    @CsvSource(delimiter = ';', value = {
            "{}; true", "{\"minAge\":19,\"maxAge\":99}; true", "{\"minAge\":30,\"maxAge\":30}; true", "{\"minAge\":30}; true",
            "{\"minAge\":18}; false", "{\"maxAge\":100}; false", "{\"minAge\":31,\"maxAge\":30}; false",
            "{\"minHeight\":50,\"maxHeight\":250}; true", "{\"minHeight\":49}; false", "{\"maxHeight\":251}; false", "{\"minHeight\":171,\"maxHeight\":170}; false",
            "{\"cities\":[\"a\",\"b\",\"c\"]}; true", "{\"cities\":[\"a\",\"b\",\"c\",\"d\"]}; false", "{\"cities\":[\" \"]}; false", "{\"cities\":[null]}; false",
            "{\"mbtis\":[null]}; false"})
    @DisplayName("나이 19~99, 키 50~250, 순서가 맞아야 하고, 지역은 3곳까지")
    void validation(String json, boolean valid) {
        assertThat(VALIDATOR.validate(parse(json)).isEmpty()).isEqualTo(valid);
    }

    @ParameterizedTest
    @CsvSource(delimiter = ';', value = {
            "{}; 0", "{\"minAge\":20}; 0", "{\"cities\":[\"경기도\"]}; 1", "{\"cities\":[\"서울특별시\"]}; 0",
            "{\"minHeight\":175}; 1", "{\"maxHeight\":175}; 1", "{\"minHeight\":176}; 0", "{\"maxHeight\":174}; 0",
            "{\"mbtis\":[\"ENFP\",\"INFP\"],\"religions\":[\"NONE\"],\"smoker\":\"N\",\"drinker\":\"N\"}; 3",
            "{\"hobbies\":[\"TRAVEL\",\"MOVIE\"]}; 1", "{\"bloodTypes\":[\"A+\"],\"hasChildren\":\"N\"}; 0"})
    @DisplayName("맞는 조건의 수. 상대가 입력하지 않은 항목은 맞지 않은 것으로 본다")
    void matchCount(String json, int expected) {
        UserProfileEntity target = mock(UserProfileEntity.class);
        when(target.getHeight()).thenReturn(new BigDecimal("175.90"));
        when(target.getMbti()).thenReturn(MbtiCode.INFP);
        when(target.getReligion()).thenReturn(ReligionCode.NONE);
        when(target.getIsSmoker()).thenReturn(YesNoCode.NO);
        when(target.getIsDrinker()).thenReturn(YesNoCode.YES);
        assertThat(PreferenceMatch.count(ServiceModeCode.MATCH, parse(json), target, Set.of(HobbyCode.TRAVEL), "경기도")).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({"MATCH, 7", "DATE, 2"})
    @DisplayName("소개팅에서는 연 소득·결혼·가족 조건을 빼고 세고, 최종 학력과 종교는 그대로 센다")
    void matchCountByService(ServiceModeCode mode, int expected) {
        UserProfileEntity target = mock(UserProfileEntity.class);
        when(target.getIncomeRange()).thenReturn(IncomeRangeCode.values()[0]);
        when(target.getMaritalStatus()).thenReturn(MaritalStatusCode.values()[0]);
        when(target.getMarriagePlan()).thenReturn(MarriagePlanCode.values()[0]);
        when(target.getSiblingOrder()).thenReturn(SiblingOrderCode.values()[0]);
        when(target.getHasChildren()).thenReturn(YesNoCode.NO);
        when(target.getEducationLevel()).thenReturn(EducationLevelCode.values()[0]);
        when(target.getReligion()).thenReturn(ReligionCode.values()[0]);
        PreferenceDto.Preference wanted = new PreferenceDto.Preference(null, null, null, null, null, null, null, List.of(EducationLevelCode.values()), null,
                List.of(ReligionCode.values()), null, List.of(IncomeRangeCode.values()), List.of(MaritalStatusCode.values()),
                List.of(MarriagePlanCode.values()), List.of(SiblingOrderCode.values()), null, null, null, YesNoCode.NO);
        assertThat(PreferenceMatch.count(mode, wanted, target, Set.of(), null)).isEqualTo(expected);
    }

    private static PreferenceDto.PatchRequest patch(String json) {
        return JSON.readValue(json, PreferenceDto.PatchRequest.class);
    }

    @Test
    @DisplayName("묶음별 변경: 보낸 묶음만 바뀌고, 묶음 안에서 뺀 항목은 상관없음이 된다")
    void patchGroups() {
        PreferenceDto.Preference all = parse("""
                {"minAge":25,"maxAge":35,"minHeight":160,"maxHeight":180,"cities":["경기도"],"mbtis":["INFP"],"bloodTypes":["A+"],"educationLevels":["%s"],
                 "jobCategories":["%s"],"religions":["NONE"],"bodyTypes":["NORMAL"],"incomeRanges":["PRIVATE"],"maritalStatuses":["SINGLE"],
                 "marriagePlans":["UNDECIDED"],"siblingOrders":["FIRST"],"hobbies":["TRAVEL"],"smoker":"N","drinker":"N","hasChildren":"N"}"""
                .formatted(EducationLevelCode.values()[0].getCode(), JobCategoryCode.values()[0].getCode()));
        when(profiles.findForUpdate(1L)).thenReturn(Optional.of(mock(UserProfileEntity.class)));
        when(ideals.findById(1L)).thenReturn(Optional.of(UserIdealEntity.create(1L, all)));
        when(ideals.save(any())).thenAnswer(call -> call.getArgument(0));

        PreferenceDto.Preference saved = service.patch(1L, patch("{\"appearance\":{\"mbtis\":[\"ENFP\",\"ENFP\"]}}"));
        assertThat(saved.mbtis()).containsExactly(MbtiCode.ENFP);
        assertThat(saved.bloodTypes()).isEmpty();
        assertThat(saved.bodyTypes()).isEmpty();
        assertThat(saved).usingRecursiveComparison().ignoringFields("mbtis", "bloodTypes", "bodyTypes").isEqualTo(all);

        assertThat(service.patch(1L, patch("{\"basic\":{},\"hobby\":{},\"appearance\":{},\"career\":{},\"lifestyle\":{},\"family\":{}}")))
                .as("모든 묶음을 비우면 모두 상관없음").isEqualTo(PreferenceDto.Preference.NONE);
    }

    @Test
    @DisplayName("묶음별 변경: 처음 저장하는 회원은 행이 생기고, 프로필이 없는 계정은 404")
    void patchFirst() {
        when(profiles.findForUpdate(1L)).thenReturn(Optional.of(mock(UserProfileEntity.class)));
        when(ideals.save(any())).thenAnswer(call -> call.getArgument(0));
        assertThat(service.patch(1L, patch("{\"lifestyle\":{\"smoker\":\"N\"}}"))).isEqualTo(parse("{\"smoker\":\"N\"}"));
        assertThatThrownBy(() -> service.patch(2L, patch("{\"hobby\":{}}"))).isInstanceOf(UserNotFoundException.class);
    }

    @ParameterizedTest
    @CsvSource(delimiter = ';', value = {
            "{}; false", "{\"minAge\":20}; false", "{\"hobby\":{}}; true", "{\"basic\":{\"minAge\":30,\"maxAge\":30}}; true",
            "{\"basic\":{\"minAge\":31,\"maxAge\":30}}; false", "{\"basic\":{\"minAge\":18}}; false", "{\"basic\":{\"minHeight\":171,\"maxHeight\":170}}; false",
            "{\"basic\":{\"cities\":[\"a\",\"b\",\"c\",\"d\"]}}; false", "{\"appearance\":{\"mbtis\":[null]}}; false"})
    @DisplayName("묶음별 변경: 묶음이 하나는 있어야 하고, 묶음 안의 규칙은 전체 저장과 같다")
    void patchValidation(String json, boolean valid) {
        JsonMapper lenient = JsonMapper.builder().disable(tools.jackson.databind.DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES).build();
        assertThat(VALIDATOR.validate(lenient.readValue(json, PreferenceDto.PatchRequest.class)).isEmpty()).isEqualTo(valid);
    }

    @Test
    @DisplayName("상대의 MBTI·혈액형이 \"모름\"이면 이상형에서 골랐어도 맞는 것으로 세지 않는다")
    void unknownDoesNotMatch() {
        PreferenceDto.Preference wanted = parse("{\"mbtis\":[\"NONE\",\"INFP\"],\"bloodTypes\":[\"UNK\",\"A+\"]}");
        UserProfileEntity target = mock(UserProfileEntity.class);
        when(target.getMbti()).thenReturn(MbtiCode.NONE);
        when(target.getBloodType()).thenReturn(BloodTypeCode.UNKNOWN);
        assertThat(PreferenceMatch.count(ServiceModeCode.DATE, wanted, target, Set.of(), null)).isZero();

        when(target.getMbti()).thenReturn(MbtiCode.INFP);
        when(target.getBloodType()).thenReturn(BloodTypeCode.A_POS);
        assertThat(PreferenceMatch.count(ServiceModeCode.DATE, wanted, target, Set.of(), null)).isEqualTo(2);
    }
}
