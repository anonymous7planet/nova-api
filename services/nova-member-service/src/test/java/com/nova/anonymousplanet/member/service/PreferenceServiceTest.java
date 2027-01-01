package com.nova.anonymousplanet.member.service;

import com.nova.anonymousplanet.member.configuration.ServiceModeProperties;
import com.nova.anonymousplanet.member.exception.MemberErrorCode;
import com.nova.anonymousplanet.core.exception.category.BadRequestException;
import java.time.LocalDate;
import java.time.Clock;
import com.nova.anonymousplanet.member.dto.v1.PreferenceDto;
import com.nova.anonymousplanet.member.entity.UserIdealEntity;
import com.nova.anonymousplanet.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.member.repository.UserIdealRepository;
import com.nova.anonymousplanet.member.repository.UserProfileRepository;
import com.nova.anonymousplanet.member.exception.user.UserNotFoundException;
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
 * packageName : com.nova.anonymousplanet.member.service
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
    private final PreferenceService service = new PreferenceService(ideals, profiles,
            new ServiceModeService(new ServiceModeProperties(24, 31), profiles, mock(DatingItemService.class), Clock.systemUTC()));

    private static PreferenceDto.Preference parse(String json) {
        return JSON.readValue(json, PreferenceDto.Preference.class);
    }

    /** 소개팅 회원이 화면에서 모두 고른 값. 맞선 전용 항목은 비어 있다 */
    private static final String DATE_FULL = """
            {"minAge":20,"maxAge":30,"minHeight":160,"maxHeight":180,"cities":["경기"],"hobbies":["TRAVEL"],"bodyTypes":["NORMAL"],"mbtis":["INFP"],
             "bloodTypes":["A+"],"jobCategories":["%s"],"educationLevels":["%s"],"smoker":"N","drinker":"N","religions":["NONE"]}"""
            .formatted(JobCategoryCode.values()[0].getCode(), EducationLevelCode.values()[0].getCode());

    private void member(int age) {
        UserProfileEntity profile = mock(UserProfileEntity.class);
        when(profile.getBirthDate()).thenReturn(LocalDate.now().minusYears(age).minusDays(30));
        when(profiles.findForUpdate(1L)).thenReturn(Optional.of(profile));
        when(profiles.findById(1L)).thenReturn(Optional.of(profile));
        when(ideals.save(any())).thenAnswer(call -> call.getArgument(0));
    }

    private static void assertCode(Runnable call, MemberErrorCode code) {
        assertThatThrownBy(call::run).isInstanceOfSatisfying(BadRequestException.class, e -> assertThat(e.getErrorCode()).isEqualTo(code));
    }

    @Test
    @DisplayName("정하지 않은 회원은 모든 조건이 비어 있고, 화면에 보이는 묶음이 모두 '아직 정하지 않음'이다")
    void none() {
        member(22);
        PreferenceDto.Response response = service.get(1L);
        assertThat(response.preference()).isEqualTo(parse("{}")).isEqualTo(PreferenceDto.Preference.NONE);
        assertThat(response.undecidedGroups()).containsExactly("basic", "hobby", "appearance", "career", "lifestyle");
        member(40);
        assertThat(service.get(1L).undecidedGroups()).containsExactlyElementsOf(PreferenceRules.GROUPS);
    }

    @Test
    @DisplayName("소개팅 회원은 보이는 항목만 다 고르면 저장되고, 맞선 회원은 연소득·결혼·가족 조건도 골라야 한다")
    void update() {
        member(22);
        PreferenceDto.Response saved = service.update(1L, parse(DATE_FULL.replace("[\"경기\"]", "[\"경기도\",\" 경기 \"]")));
        assertThat(saved.preference().cities()).containsExactly("경기");
        assertThat(saved.undecidedGroups()).isEmpty();

        member(40);
        assertCode(() -> service.update(1L, parse(DATE_FULL.replace("\"minAge\":20", "\"minAge\":24"))), MemberErrorCode.PREFERENCE_INCOMPLETE);
    }

    @ParameterizedTest
    @CsvSource(delimiter = ';', value = {"22; 19; 30; true", "22; 19; 31; false", "40; 24; 49; true", "40; 23; 40; false"})
    @DisplayName("나이는 소개팅 19~30세, 맞선 24~49세 안에서 고른다")
    void ageByService(int age, int min, int max, boolean valid) {
        member(age);
        Runnable patch = () -> service.patch(1L, patch("{\"basic\":{\"minAge\":%d,\"maxAge\":%d,\"minHeight\":160,\"maxHeight\":180,\"cities\":[\"경기\"]}}".formatted(min, max)));
        if (valid) {
            patch.run();
        } else {
            assertCode(patch, MemberErrorCode.PREFERENCE_AGE_RANGE);
        }
    }

    @Test
    @DisplayName("예전에 저장한 범위 밖 값은 다시 골라야 하는 묶음으로 알려 준다")
    void oldValuesUndecided() {
        member(22);
        when(ideals.findById(1L)).thenReturn(Optional.of(UserIdealEntity.create(1L,
                parse(DATE_FULL.replace("\"minHeight\":160", "\"minHeight\":171")))));
        assertThat(service.get(1L).undecidedGroups()).containsExactly("basic");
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
        PreferenceDto.Preference all = new PreferenceDto.Preference(19, 49, 140, 200, List.of(longCity + "1", longCity + "2", longCity + "3"),
                List.of(MbtiCode.values()), List.of(BloodTypeCode.values()), List.of(EducationLevelCode.values()[0]), List.of(JobCategoryCode.values()[0]),
                List.of(ReligionCode.values()), List.of(BodyTypeCode.values()), List.of(IncomeRangeCode.values()), List.of(MaritalStatusCode.values()),
                List.of(MarriagePlanCode.values()), List.of(SiblingOrderCode.values()), List.of(HobbyCode.values()), YesNoCode.NO, YesNoCode.NO, YesNoCode.NO);
        assertThat(VALIDATOR.validate(all)).isEmpty();
        String json = JSON.writeValueAsString(all);
        assertThat(json).hasSizeLessThan(4000).doesNotContain("Ordered");
        assertThat(parse(json)).isEqualTo(all);
    }

    @ParameterizedTest
    @CsvSource(delimiter = ';', value = {
            "{}; true", "{\"minAge\":19,\"maxAge\":49}; true", "{\"minAge\":30,\"maxAge\":30}; true", "{\"minAge\":30}; true",
            "{\"minAge\":18}; false", "{\"maxAge\":50}; false", "{\"minAge\":31,\"maxAge\":30}; false",
            "{\"minHeight\":140,\"maxHeight\":200}; true", "{\"minHeight\":135}; false", "{\"maxHeight\":205}; false", "{\"minHeight\":171}; false", "{\"minHeight\":175,\"maxHeight\":170}; false",
            "{\"cities\":[\"a\",\"b\",\"c\"]}; true", "{\"cities\":[\"a\",\"b\",\"c\",\"d\"]}; false", "{\"cities\":[\" \"]}; false", "{\"cities\":[null]}; false",
            "{\"mbtis\":[null]}; false", "{\"educationLevels\":[\"HIGH\",\"MIDDLE\"]}; false"})
    @DisplayName("나이 19~49, 키 140~200(5cm 단위), 순서가 맞아야 하고, 지역은 3곳까지, 직업군·학력은 하나")
    void validation(String json, boolean valid) {
        assertThat(VALIDATOR.validate(parse(json)).isEmpty()).isEqualTo(valid);
    }

    @ParameterizedTest
    @CsvSource(delimiter = ';', value = {
            "{}; 0", "{\"minAge\":20}; 0", "{\"cities\":[\"경기\"]}; 1", "{\"cities\":[\"서울\"]}; 0",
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
        assertThat(PreferenceMatch.count(ServiceModeCode.MATCH, parse(json), target, Set.of(HobbyCode.TRAVEL), "경기")).isEqualTo(expected);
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
    @DisplayName("묶음별 변경: 보낸 묶음만 바뀌고, 보낸 묶음에 빈 항목이 있으면 거절한다")
    void patchGroups() {
        PreferenceDto.Preference all = parse("""
                {"minAge":25,"maxAge":35,"minHeight":160,"maxHeight":180,"cities":["경기"],"mbtis":["INFP"],"bloodTypes":["A+"],"educationLevels":["%s"],
                 "jobCategories":["%s"],"religions":["NONE"],"bodyTypes":["NORMAL"],"incomeRanges":["PRIVATE"],"maritalStatuses":["SINGLE"],
                 "marriagePlans":["UNDECIDED"],"siblingOrders":["FIRST"],"hobbies":["TRAVEL"],"smoker":"N","drinker":"N","hasChildren":"N"}"""
                .formatted(EducationLevelCode.values()[0].getCode(), JobCategoryCode.values()[0].getCode()));
        member(40);
        when(ideals.findById(1L)).thenReturn(Optional.of(UserIdealEntity.create(1L, all)));

        PreferenceDto.Preference saved = service.patch(1L, patch("{\"appearance\":{\"mbtis\":[\"ENFP\",\"ENFP\"],\"bodyTypes\":[\"NORMAL\"],\"bloodTypes\":[\"A+\"]}}")).preference();
        assertThat(saved.mbtis()).containsExactly(MbtiCode.ENFP);
        assertThat(saved).usingRecursiveComparison().ignoringFields("mbtis").isEqualTo(all);

        assertCode(() -> service.patch(1L, patch("{\"appearance\":{\"mbtis\":[\"ENFP\"]}}")), MemberErrorCode.PREFERENCE_INCOMPLETE);
    }

    @Test
    @DisplayName("묶음별 변경: 처음 저장하는 회원은 행이 생기고, 프로필이 없는 계정은 404")
    void patchFirst() {
        member(22);
        PreferenceDto.Response saved = service.patch(1L, patch("{\"lifestyle\":{\"smoker\":\"N\",\"drinker\":\"N\",\"religions\":[\"NONE\"]}}"));
        assertThat(saved.preference()).isEqualTo(parse("{\"smoker\":\"N\",\"drinker\":\"N\",\"religions\":[\"NONE\"]}"));
        assertThat(saved.undecidedGroups()).containsExactly("basic", "hobby", "appearance", "career");
        assertThatThrownBy(() -> service.patch(2L, patch("{\"hobby\":{}}"))).isInstanceOf(UserNotFoundException.class);
    }

    @ParameterizedTest
    @CsvSource(delimiter = ';', value = {
            "{}; false", "{\"minAge\":20}; false", "{\"hobby\":{}}; true", "{\"basic\":{\"minAge\":30,\"maxAge\":30}}; true",
            "{\"basic\":{\"minAge\":31,\"maxAge\":30}}; false", "{\"basic\":{\"minAge\":18}}; false", "{\"basic\":{\"minHeight\":175,\"maxHeight\":170}}; false",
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
