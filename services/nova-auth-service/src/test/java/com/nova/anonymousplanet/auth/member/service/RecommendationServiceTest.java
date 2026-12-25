package com.nova.anonymousplanet.auth.member.service;

import com.nova.anonymousplanet.auth.entity.UserEntity;
import com.nova.anonymousplanet.auth.exception.user.UserNotFoundException;
import com.nova.anonymousplanet.auth.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.auth.member.entity.UserRecommendationEntity;
import com.nova.anonymousplanet.auth.member.repository.FriendRequestRepository;
import com.nova.anonymousplanet.auth.member.repository.UserHobbyRepository;
import com.nova.anonymousplanet.auth.member.repository.UserIntroductionRepository;
import com.nova.anonymousplanet.auth.member.repository.UserProfileImageRepository;
import com.nova.anonymousplanet.auth.member.repository.UserProfileRepository;
import com.nova.anonymousplanet.auth.member.repository.UserRecommendationRepository;
import com.nova.anonymousplanet.auth.repository.UserRepository;
import com.nova.anonymousplanet.core.constant.GenderCode;
import com.nova.anonymousplanet.core.constant.YesNoCode;
import com.nova.anonymousplanet.persistence.crypto.EncryptionProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullSource;
import org.springframework.data.domain.Limit;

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
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.service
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
    private final UserRepository users = mock(UserRepository.class);
    private final RecommendationService service = new RecommendationService(recommendations, profiles, mock(FriendRequestRepository.class), users, mock(UserHobbyRepository.class),
            mock(UserIntroductionRepository.class), mock(UserProfileImageRepository.class), mock(EncryptionProvider.class), CLOCK);
    private final List<UserRecommendationEntity> saved = new ArrayList<>();

    @BeforeEach
    void setUp() {
        when(recommendations.saveAll(any())).thenAnswer(call -> {
            call.<Iterable<UserRecommendationEntity>>getArgument(0).forEach(saved::add);
            return saved;
        });
    }

    /** 번호가 작을수록 나와 나이가 가까워 점수가 높다 */
    private static UserProfileEntity profile(long id, GenderCode gender) {
        UserEntity user = mock(UserEntity.class);
        when(user.getUuid()).thenReturn("user-" + id);
        UserProfileEntity profile = mock(UserProfileEntity.class);
        when(profile.getId()).thenReturn(id);
        when(profile.getUser()).thenReturn(user);
        when(profile.getGender()).thenReturn(gender);
        when(profile.getBirthDate()).thenReturn(LocalDate.of(1990 + (int) id, 1, 1));
        return profile;
    }

    private void candidates(GenderCode me, GenderCode expected, int count) {
        UserProfileEntity myProfile = profile(0L, me);
        when(profiles.findForUpdate(0L)).thenReturn(Optional.of(myProfile));
        List<UserProfileEntity> targets = LongStream.rangeClosed(1, count).mapToObj(id -> profile(id, expected)).toList();
        when(recommendations.findCandidates(eq(0L), eq(expected), any(), any(), any(Limit.class))).thenReturn(targets);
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
        MatchScore score = new MatchScore(10, 5, 10, 5);
        List<UserRecommendationEntity> today = List.of(
                UserRecommendationEntity.create(0L, 9L, TODAY, 1, score, false), UserRecommendationEntity.create(0L, 1L, TODAY, 2, score, false));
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
    @DisplayName("프로필: 소개되지 않은 회원, 없는 회원, 프로필이 없는 계정은 404")
    void notFound() {
        UserEntity stranger = mock(UserEntity.class);
        when(stranger.getId()).thenReturn(7L);
        when(users.findByUuid("stranger")).thenReturn(Optional.of(stranger));
        assertThatThrownBy(() -> service.getProfile(0L, "stranger")).isInstanceOf(UserNotFoundException.class);
        assertThatThrownBy(() -> service.getProfile(0L, "none")).isInstanceOf(UserNotFoundException.class);
        assertThatThrownBy(() -> service.getToday(99L)).isInstanceOf(UserNotFoundException.class);
    }
}
