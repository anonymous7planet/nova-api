package com.nova.anonymousplanet.member.service;

import com.nova.anonymousplanet.sample.constant.IncomeRangeCode;
import com.nova.anonymousplanet.sample.constant.ServiceModeCode;
import com.nova.anonymousplanet.member.exception.user.UserNotFoundException;
import com.nova.anonymousplanet.member.constant.SurveyCategoryCode;
import com.nova.anonymousplanet.member.dto.v1.SurveyQuestionDto;
import com.nova.anonymousplanet.member.dto.v1.MatchingWeightDto;
import com.nova.anonymousplanet.member.dto.v1.RecommendationDto;
import com.nova.anonymousplanet.member.entity.MatchingWeightEntity;
import com.nova.anonymousplanet.member.entity.SurveyAnswerEntity;
import com.nova.anonymousplanet.member.entity.SurveyQuestionEntity;
import com.nova.anonymousplanet.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.member.entity.UserRecommendationEntity;
import com.nova.anonymousplanet.member.repository.FriendRequestRepository;
import com.nova.anonymousplanet.member.repository.MatchingWeightRepository;
import com.nova.anonymousplanet.member.repository.SurveyAnswerRepository;
import com.nova.anonymousplanet.member.repository.UserHobbyRepository;
import com.nova.anonymousplanet.member.dto.v1.PreferenceDto;
import com.nova.anonymousplanet.member.entity.UserIdealEntity;
import com.nova.anonymousplanet.member.repository.UserIdealRepository;
import com.nova.anonymousplanet.member.repository.UserIntroductionRepository;
import com.nova.anonymousplanet.member.repository.UserProfileImageRepository;
import com.nova.anonymousplanet.member.repository.UserProfileRepository;
import com.nova.anonymousplanet.member.repository.UserRecommendationRepository;
import com.nova.anonymousplanet.core.constant.GenderCode;
import com.nova.anonymousplanet.core.constant.YesNoCode;
import com.nova.anonymousplanet.persistence.crypto.EncryptionProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullSource;
import org.springframework.data.domain.Limit;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.LongStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.service
 * fileName : RecommendationServiceTest
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 하루 3명을 뽑는 규칙
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
class RecommendationServiceTest {

    /** 한국 시간으로는 12월 25일 */
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-24T15:30:00Z"), ZoneOffset.UTC);
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 25);

    private final UserRecommendationRepository recommendations = mock(UserRecommendationRepository.class);
    private final UserProfileRepository profiles = mock(UserProfileRepository.class);
    private final UserIdealRepository ideals = mock(UserIdealRepository.class);
    private final SurveyAnswerRepository surveyAnswers = mock(SurveyAnswerRepository.class);
    private final MatchingWeightRepository weights = mock(MatchingWeightRepository.class);
    private final EncryptionProvider encryption = mock(EncryptionProvider.class);
    private final DatingItemService items = mock(DatingItemService.class);
    private final RecommendationService service = new RecommendationService(recommendations, profiles, mock(FriendRequestRepository.class), ideals, mock(UserHobbyRepository.class), mock(com.nova.anonymousplanet.member.repository.UserSpecialtyRepository.class),
            mock(UserIntroductionRepository.class), mock(UserProfileImageRepository.class), surveyAnswers, weights, items, encryption, CLOCK, mock(com.nova.anonymousplanet.member.repository.ChatRoomRepository.class));
    private final List<UserRecommendationEntity> saved = new ArrayList<>();

    @BeforeEach
    void setUp() {
        useWeight(1L, 40, 25, 20, 15);
        when(recommendations.saveAll(any())).thenAnswer(call -> {
            call.<Iterable<UserRecommendationEntity>>getArgument(0).forEach(saved::add);
            return saved;
        });
    }

    private void useWeight(Long id, int hobby, int age, int region, int lifestyle) {
        MatchingWeightEntity weight = MatchingWeightEntity.create(new MatchingWeightDto.UpdateRequest(hobby, age, region, lifestyle));
        ReflectionTestUtils.setField(weight, "id", id);
        when(weights.getCurrent()).thenReturn(weight);
    }

    @Test
    @DisplayName("지금 비율로 점수를 계산하고, 어떤 비율을 썼는지 남긴다")
    void usesCurrentWeight() {
        useWeight(7L, 0, 100, 0, 0);
        candidates(GenderCode.MALE, GenderCode.FEMALE, 1);
        service.getToday(0L);
        assertThat(saved).singleElement().satisfies(recommendation -> {
            assertThat(recommendation.getWeightId()).isEqualTo(7L);
            assertThat(recommendation.getTotalScore()).as("한 살 차이 22/25").isEqualTo(88);
        });
    }

    /** 번호가 작을수록 나와 나이가 가까워 점수가 높다 */
    private static UserProfileEntity profile(long id, GenderCode gender) {
        UserProfileEntity profile = mock(UserProfileEntity.class);
        when(profile.getId()).thenReturn(id);
        when(profile.getUserUuid()).thenReturn("user-" + id);
        when(profile.getGender()).thenReturn(gender);
        when(profile.getServiceMode()).thenReturn(ServiceModeCode.DATE);
        when(profile.isDatingEnabled()).thenReturn(true);
        when(profile.getBirthDate()).thenReturn(LocalDate.of(1990 + (int) id, 1, 1));
        return profile;
    }

    private void candidates(GenderCode me, GenderCode expected, int count) {
        UserProfileEntity myProfile = profile(0L, me);
        when(profiles.findForUpdate(0L)).thenReturn(Optional.of(myProfile));
        List<UserProfileEntity> targets = LongStream.rangeClosed(1, count).mapToObj(id -> profile(id, expected)).toList();
        when(recommendations.findCandidates(eq(0L), eq(ServiceModeCode.DATE), eq(expected), any(), any(), any(), any(Limit.class))).thenReturn(targets);
        when(recommendations.findVisible(anyLong(), any(), any())).thenReturn(targets);
    }

    @ParameterizedTest
    @CsvSource({"MALE, FEMALE", "FEMALE, MALE"})
    @DisplayName("이성만, 점수가 높은 두 명과 무작위 한 명을 한국 날짜로 저장한다")
    void picksOppositeGender(GenderCode me, GenderCode expected) {
        candidates(me, expected, 6);
        assertThat(service.getToday(0L)).hasSize(3);
        assertThat(saved).extracting(UserRecommendationEntity::getSortOrder).containsExactly(1, 2, 3);
        assertThat(saved).extracting(UserRecommendationEntity::getRecommendedOn).containsOnly(TODAY);
        assertThat(saved).extracting(UserRecommendationEntity::getTargetUserId).startsWith(1L, 2L).doesNotHaveDuplicates();
        assertThat(saved).extracting(UserRecommendationEntity::getIsRandom).containsExactly(YesNoCode.NO, YesNoCode.NO, YesNoCode.YES);
    }

    @ParameterizedTest
    @CsvSource({"0", "1", "2", "3"})
    @DisplayName("소개할 회원이 3명 이하면 있는 만큼만 소개한다")
    void fewCandidates(int count) {
        candidates(GenderCode.MALE, GenderCode.FEMALE, count);
        assertThat(service.getToday(0L)).hasSize(count);
        assertThat(saved).extracting(UserRecommendationEntity::getIsRandom).doesNotContain(YesNoCode.YES);
    }

    @Test
    @DisplayName("오늘 많이 소개된 회원은 뒤로 미루되, 모자라면 채운다")
    void crowded() {
        candidates(GenderCode.MALE, GenderCode.FEMALE, 5);
        when(recommendations.findTargetsShownAtLeast(TODAY, RecommendationService.DAILY_EXPOSURE_LIMIT)).thenReturn(List.of(1L, 2L, 3L));
        service.getToday(0L);
        assertThat(saved).extracting(UserRecommendationEntity::getTargetUserId).containsExactly(4L, 5L, 1L);
    }

    @Test
    @DisplayName("후보 조회에 같은 회원이 겹쳐 나와도 한 번만 소개한다")
    void duplicatedCandidates() {
        candidates(GenderCode.MALE, GenderCode.FEMALE, 2);
        List<UserProfileEntity> targets = recommendations.findCandidates(0L, ServiceModeCode.DATE, GenderCode.FEMALE, null, null, null, Limit.of(1));
        List<UserProfileEntity> doubled = List.of(targets.get(0), targets.get(1), targets.get(0), targets.get(1), targets.get(0), targets.get(1));
        when(recommendations.findCandidates(eq(0L), any(), any(), any(), any(), any(), any(Limit.class))).thenReturn(doubled);

        service.getToday(0L);

        assertThat(saved).extracting(UserRecommendationEntity::getTargetUserId).containsExactlyInAnyOrder(1L, 2L);
    }

    private void ideal(Integer minAge, Integer maxAge, String... cities) {
        PreferenceDto.Preference wanted = new PreferenceDto.Preference(minAge, maxAge, null, null, List.of(cities),
                null, null, null, null, null, null, null, null, null, null, null, null, null, null);
        when(ideals.findById(0L)).thenReturn(Optional.of(UserIdealEntity.create(0L, wanted)));
    }

    /** 이 회원들만 경기에 산다 */
    private void livesInGyeonggi(long... ids) {
        when(encryption.decrypt("enc")).thenReturn("경기");
        List<UserProfileEntity> targets = recommendations.findVisible(0L, List.of(), null);
        LongStream.of(ids).forEach(id -> when(targets.get((int) id - 1).getCity()).thenReturn("enc"));
    }

    @Test
    @DisplayName("이상형 나이: 만 나이의 경계가 되는 생일로 바꿔 찾고, 정하지 않으면 성인인지만 본다")
    void idealAge() {
        candidates(GenderCode.MALE, GenderCode.FEMALE, 1);
        service.getToday(0L);
        verify(recommendations).findCandidates(eq(0L), any(), any(), any(), isNull(), eq(LocalDate.of(2007, 12, 25)), any());
        ideal(25, 35);
        service.getToday(0L);
        verify(recommendations).findCandidates(eq(0L), any(), any(), any(), eq(LocalDate.of(1990, 12, 25)), eq(LocalDate.of(2001, 12, 25)), any());
    }

    /** 나와 6번 회원만 설문 6개에 똑같이 답했다 */
    private void sameAnswers() {
        SurveyQuestionDto.Choice choice = new SurveyQuestionDto.Choice("보기", "Choice", null, null);
        when(surveyAnswers.findAllMine(0L)).thenReturn(LongStream.rangeClosed(1, 6).mapToObj(id -> {
            SurveyQuestionEntity question = SurveyQuestionEntity.create(
                    new SurveyQuestionDto.SaveRequest(SurveyCategoryCode.MONEY, "질문", "Question", null, null, List.of(choice, choice), null, null, null, null, null), 10);
            ReflectionTestUtils.setField(question, "id", id);
            return new SurveyAnswerRepository.Row(SurveyAnswerEntity.create(0L, id, 1, null, TODAY), question);
        }).toList());
        when(surveyAnswers.findShared(eq(0L), any())).thenReturn(
                LongStream.rangeClosed(1, 6).mapToObj(id -> new SurveyAnswerRepository.Choice(6L, id, 1)).toList());
    }

    @Test
    @DisplayName("맞선: 설문 답이 비슷한 회원을 먼저 소개하고, 점수를 남기고, 비슷한 분류를 카드에 넣는다")
    void survey() {
        candidates(GenderCode.MALE, GenderCode.FEMALE, 6);
        List<UserProfileEntity> targets = recommendations.findVisible(0L, List.of(), null);
        UserProfileEntity me = profiles.findForUpdate(0L).orElseThrow();
        when(me.getServiceMode()).thenReturn(ServiceModeCode.MATCH);
        targets.forEach(target -> when(target.getServiceMode()).thenReturn(ServiceModeCode.MATCH));
        when(recommendations.findCandidates(eq(0L), eq(ServiceModeCode.MATCH), any(), any(), any(), any(), any(Limit.class)))
                .thenReturn(targets.subList(3, 6)); // 나이 점수: 4번 13점, 5번 10점, 6번 7점
        sameAnswers();

        assertThat(service.getToday(0L).getFirst().similarCategories()).containsExactly(SurveyCategoryCode.MONEY);
        assertThat(saved).extracting(UserRecommendationEntity::getTargetUserId).containsExactly(6L, 4L, 5L);
        assertThat(saved.getFirst().getSurveyScore()).isEqualTo(100);
        assertThat(saved.getFirst().getSurveyCount()).isEqualTo(6);
        assertThat(saved.get(1).getSurveyCount()).isZero();
    }

    @Test
    @DisplayName("소개팅에서는 설문을 보지 않는다")
    void surveyOnlyInMatchMode() {
        candidates(GenderCode.MALE, GenderCode.FEMALE, 3);
        sameAnswers();
        assertThat(service.getToday(0L)).allSatisfy(card -> assertThat(card.similarCategories()).isEmpty());
        verify(surveyAnswers, never()).findAllMine(any());
    }

    @Test
    @DisplayName("이상형 지역: 점수가 낮아도 먼저 소개하고, 모자라면 다른 지역으로 채운다")
    void idealCity() {
        candidates(GenderCode.MALE, GenderCode.FEMALE, 6);
        livesInGyeonggi(5, 6);
        ideal(null, null, "서울", "경기");
        service.getToday(0L);
        assertThat(saved).extracting(UserRecommendationEntity::getTargetUserId).hasSize(3).startsWith(5L, 6L);
    }

    @ParameterizedTest
    @CsvSource({"DATE, 1", "MATCH, 6"})
    @DisplayName("이상형 연 소득: 맞선에서는 맞는 회원을 먼저 소개하고, 소개팅에서는 저장돼 있어도 순서가 바뀌지 않는다")
    void idealIncomeOnlyForMatch(ServiceModeCode mode, long first) {
        candidates(GenderCode.MALE, GenderCode.FEMALE, 6);
        UserProfileEntity me = profiles.findForUpdate(0L).orElseThrow();
        when(me.getServiceMode()).thenReturn(mode);
        List<UserProfileEntity> targets = recommendations.findVisible(0L, null, null);
        when(targets.getLast().getIncomeRange()).thenReturn(IncomeRangeCode.values()[0]);
        when(recommendations.findCandidates(eq(0L), eq(mode), any(), any(), any(), any(), any(Limit.class))).thenReturn(targets);
        UserIdealEntity ideal = UserIdealEntity.create(0L, new PreferenceDto.Preference(null, null, null, null, null, null, null, null, null,
                null, null, List.of(IncomeRangeCode.values()), null, null, null, null, null, null, null));
        when(ideals.findById(0L)).thenReturn(Optional.of(ideal));
        service.getToday(0L);
        assertThat(saved).extracting(UserRecommendationEntity::getTargetUserId).startsWith(first);
    }

    @ParameterizedTest
    @CsvSource(nullValues = "-", value = {"2007-12-26", "-"})
    @DisplayName("만 19세 미만이거나 생년월일이 없는 회원에게는 아무도 소개하지 않는다")
    void notAdult(LocalDate birthDate) {
        candidates(GenderCode.MALE, GenderCode.FEMALE, 3);
        UserProfileEntity me = profiles.findForUpdate(0L).orElseThrow();
        when(me.getBirthDate()).thenReturn(birthDate);
        assertThat(service.getToday(0L)).isEmpty();
        verify(recommendations, never()).saveAll(any());
    }

    @RepeatedTest(10)
    @DisplayName("이상형을 정했으면 무작위 한 명도 조건에 많이 맞는 20명 안에서 뽑는다")
    void idealRandomRange() {
        candidates(GenderCode.MALE, GenderCode.FEMALE, 40);
        livesInGyeonggi(LongStream.rangeClosed(1, 22).toArray());
        ideal(null, null, "경기");
        service.getToday(0L);
        assertThat(saved).extracting(UserRecommendationEntity::getTargetUserId).startsWith(1L, 2L)
                .last().satisfies(id -> assertThat(id).isBetween(3L, 2L + RecommendationService.RANDOM_RANGE));
    }

    @ParameterizedTest
    @NullSource
    @EnumSource(value = GenderCode.class, names = "OTHER")
    @DisplayName("성별이 기타이거나 없으면 소개하지 않는다")
    void noOpposite(GenderCode gender) {
        UserProfileEntity me = profile(0L, gender);
        when(profiles.findForUpdate(0L)).thenReturn(Optional.of(me));
        assertThat(service.getToday(0L)).isEmpty();
        verify(recommendations, never()).saveAll(any());
    }

    @Test
    @DisplayName("오늘 이미 소개했으면 새로 뽑지 않고, 지금 볼 수 없는 회원은 뺀다")
    void sameDay() {
        candidates(GenderCode.MALE, GenderCode.FEMALE, 1);
        MatchScore score = new MatchScore(10, 5, 10, 5, SurveyMatch.NONE);
        List<UserRecommendationEntity> today = List.of(
                UserRecommendationEntity.create(0L, 9L, TODAY, 1, score, 1L, false), UserRecommendationEntity.create(0L, 1L, TODAY, 2, score, 1L, false));
        when(recommendations.findByUserIdAndRecommendedOnOrderBySortOrderAsc(0L, TODAY)).thenReturn(today);
        when(recommendations.findBetween(eq(0L), any())).thenReturn(today);
        assertThat(service.getToday(0L)).singleElement().satisfies(card -> {
            assertThat(card.userUuid()).isEqualTo("user-1");
            assertThat(card.score()).isEqualTo(30);
            assertThat(card.age()).isEqualTo(35);
        });
        verify(recommendations, never()).saveAll(any());
    }

    @Test
    @DisplayName("관리자가 이어 준 소개만 있는 날에도 자동 소개 3명이 나오고, 이어 준 회원은 뒤에 붙는다")
    void manualDoesNotReplaceAutomatic() {
        candidates(GenderCode.MALE, GenderCode.FEMALE, 4);
        List<UserProfileEntity> targets = recommendations.findVisible(0L, List.of(), null);
        when(recommendations.findCandidates(eq(0L), any(), any(), any(), any(), any(), any()))
                .thenReturn(targets.subList(0, 3));
        MatchScore score = new MatchScore(10, 5, 10, 5, SurveyMatch.NONE);
        when(recommendations.findByUserIdAndRecommendedOnOrderBySortOrderAsc(0L, TODAY))
                .thenReturn(List.of(UserRecommendationEntity.createManual(0L, 4L, TODAY, 4, score, 1L, 9L)));

        assertThat(service.getToday(0L)).extracting(RecommendationDto.CardResponse::userUuid).hasSize(4).endsWith("user-4");
        assertThat(saved).hasSize(3).noneMatch(UserRecommendationEntity::isManual);
    }

    @Test
    @DisplayName("수동 매칭 후보: 점수가 높은 순서이고, 상대가 원하는 나이가 아니면 뺀다")
    void manualCandidates() {
        UserProfileEntity me = profile(0L, GenderCode.MALE); // 1990-01-01, 만 36세
        List<UserProfileEntity> targets = LongStream.of(3, 1, 2, 4).mapToObj(id -> profile(id, GenderCode.FEMALE)).toList();
        when(recommendations.findManualCandidates(eq(0L), eq(ServiceModeCode.DATE), eq(GenderCode.FEMALE), any(), any(), any(), isNull(), any(Limit.class)))
                .thenReturn(targets);
        List<UserIdealEntity> wanted = List.of(wantedAge(1L, 30, 35), wantedAge(2L, 36, 36), wantedAge(4L, 37, null));
        when(ideals.findAllById(any())).thenReturn(wanted);

        assertThat(service.findManualCandidates(me, null)).extracting(RecommendationService.Candidate::userId).containsExactly(2L, 3L);
    }

    private static UserIdealEntity wantedAge(Long userId, Integer min, Integer max) {
        PreferenceDto.Preference preference = mock(PreferenceDto.Preference.class);
        when(preference.minAge()).thenReturn(min);
        when(preference.maxAge()).thenReturn(max);
        return UserIdealEntity.create(userId, preference);
    }

    @Test
    @DisplayName("프로필: 소개되지 않은 회원, 없는 회원, 프로필이 없는 계정은 404")
    void notFound() {
        when(profiles.findIdByUserUuid("stranger")).thenReturn(Optional.of(9L));
        assertThatThrownBy(() -> service.getProfile(0L, "stranger")).isInstanceOf(UserNotFoundException.class);
        assertThatThrownBy(() -> service.getProfile(0L, "none")).isInstanceOf(UserNotFoundException.class);
        assertThatThrownBy(() -> service.getToday(99L)).isInstanceOf(UserNotFoundException.class);
    }
}
