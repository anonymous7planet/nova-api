package com.nova.anonymousplanet.auth.member.service;

import com.nova.anonymousplanet.auth.service.InternalAccountService;
import com.nova.anonymousplanet.auth.service.LocalAccountInternalClient;
import com.nova.anonymousplanet.auth.service.MemberAccountService;
import com.nova.anonymousplanet.auth.exception.AuthErrorCode;
import com.nova.anonymousplanet.auth.exception.user.UserNotFoundException;
import com.nova.anonymousplanet.auth.member.constant.MemberModeCode;
import com.nova.anonymousplanet.auth.member.constant.NotificationTypeCode;
import com.nova.anonymousplanet.auth.member.dto.v1.ManualMatchingDto;
import com.nova.anonymousplanet.auth.member.entity.ManualMatchingEntity;
import com.nova.anonymousplanet.auth.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.auth.member.entity.UserRecommendationEntity;
import com.nova.anonymousplanet.auth.member.repository.ManualMatchingRepository;
import com.nova.anonymousplanet.auth.member.repository.UserProfileRepository;
import com.nova.anonymousplanet.auth.member.repository.UserRecommendationRepository;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.core.constant.error.ErrorCode;
import com.nova.anonymousplanet.core.exception.NovaApplicationException;
import com.nova.anonymousplanet.core.exception.category.ForbiddenException;
import com.nova.anonymousplanet.persistence.crypto.EncryptionProvider;
import com.nova.anonymousplanet.security.context.UserInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.stream.LongStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.service
 * fileName : ManualMatchingServiceTest
 * author : Jinhong Min
 * date : 2026-12-26
 * description : 수동 매칭: 소개할 쪽, 거절 조건, 후보 페이지
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-26      Jinhong Min      최초 생성
 * ==============================================
 */
class ManualMatchingServiceTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-26T01:00:00Z"), ZoneOffset.UTC);
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 26);
    private static final UserInfo ADMIN = new UserInfo(9L, "admin", UserRoleCode.ADMIN, UserStatusCode.NORMAL, "10.0.0.1");
    private static final MatchScore SCORE = new MatchScore(30, 20, 20, 10, SurveyMatch.NONE);
    private static final ManualMatchingDto.CreateRequest REQUEST = new ManualMatchingDto.CreateRequest("user-1", "user-2", "잘 맞음");

    private final ManualMatchingRepository matchings = mock(ManualMatchingRepository.class);
    private final UserRecommendationRepository recommendations = mock(UserRecommendationRepository.class);
    private final UserProfileRepository profiles = mock(UserProfileRepository.class);
    private final MemberAccountService accounts = mock(MemberAccountService.class);
    private final RecommendationService recommendationService = mock(RecommendationService.class);
    private final NotificationService notifications = mock(NotificationService.class);
    private final EncryptionProvider encryption = mock(EncryptionProvider.class);
    private final ManualMatchingService service = new ManualMatchingService(matchings, recommendations, profiles, new LocalAccountInternalClient(accounts, new InternalAccountService(accounts), CLOCK),
            recommendationService, notifications, encryption, CLOCK);
    private final UserProfileEntity me = profile(1L);
    private final UserProfileEntity target = profile(2L);

    private UserProfileEntity profile(Long id) {
        when(profiles.findIdByUserUuid("user-" + id)).thenReturn(Optional.of(id));
        UserProfileEntity profile = mock(UserProfileEntity.class);
        when(profile.getId()).thenReturn(id);
        when(profile.getUserUuid()).thenReturn("user-" + id);
        return profile;
    }

    @BeforeEach
    void setUp() {
        when(encryption.encrypt(anyString())).thenAnswer(call -> "enc:" + call.<String>getArgument(0));
        when(encryption.decrypt(anyString())).thenAnswer(call -> call.<String>getArgument(0).substring(4));
        when(profiles.findAllForUpdate(any())).thenReturn(List.of(me, target));
        when(profiles.findByUserUuid("user-1")).thenReturn(Optional.of(me));
        when(recommendationService.isRecommendable(me)).thenReturn(true);
        when(recommendationService.findManualCandidates(me, 2L)).thenReturn(List.of(candidate(target)));
        when(matchings.save(any())).thenAnswer(call -> {
            ReflectionTestUtils.setField(call.<Object>getArgument(0), "id", 5L);
            return call.getArgument(0);
        });
        when(accounts.getLoginIds(List.of(9L))).thenReturn(java.util.Map.of(9L, "manager01"));
        when(matchings.findMembers(any())).thenReturn(List.of(
                new ManualMatchingRepository.Member(1L, "user-1", "하나"), new ManualMatchingRepository.Member(2L, "user-2", "둘")));
    }

    private static RecommendationService.Candidate candidate(UserProfileEntity profile) {
        return new RecommendationService.Candidate(profile, "서울", false, 0, SCORE, 1L);
    }

    private void assertRejected(ErrorCode code) {
        assertThatThrownBy(() -> service.create(ADMIN, REQUEST))
                .isInstanceOfSatisfying(NovaApplicationException.class, e -> assertThat(e.getErrorCode()).isEqualTo(code));
        verify(matchings, never()).save(any());
        verify(notifications, never()).notify(anyLong(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("두 회원에게 서로를 소개하고 알리며, 이유는 암호화해 남긴다")
    void create() {
        ManualMatchingDto.MatchingResponse response = service.create(ADMIN, REQUEST);

        verify(recommendationService).introduce(eq(1L), eq(2L), any(), eq(5L));
        verify(recommendationService).introduce(eq(2L), eq(1L), any(), eq(5L));
        verify(notifications).notify(1L, NotificationTypeCode.NEW_RECOMMENDATION, MemberModeCode.DATING, 2L, null);
        verify(notifications).notify(2L, NotificationTypeCode.NEW_RECOMMENDATION, MemberModeCode.DATING, 1L, null);
        ArgumentCaptor<ManualMatchingEntity> saved = ArgumentCaptor.forClass(ManualMatchingEntity.class);
        verify(matchings).save(saved.capture());
        assertThat(saved.getValue().getReason()).isEqualTo("enc:잘 맞음");
        assertThat(saved.getValue().getMatchedBy()).isEqualTo(9L);
        assertThat(response.reason()).isEqualTo("잘 맞음");
        assertThat(response.matchedBy()).isEqualTo("manager01");
        assertThat(response.score()).isEqualTo(80);
        assertThat(response.members()).extracting(ManualMatchingDto.MemberResponse::userUuid).containsExactly("user-1", "user-2");
    }

    @Test
    @DisplayName("한쪽에게 이미 소개된 사이면 다른 쪽에만 소개하고 알린다")
    void oneSide() {
        when(recommendations.findBetween(1L, List.of(2L))).thenReturn(List.of(UserRecommendationEntity.create(1L, 2L, TODAY.minusDays(3), 1, SCORE, 1L, false)));

        service.create(ADMIN, REQUEST);

        verify(recommendationService, never()).introduce(eq(1L), any(), any(), any());
        verify(recommendationService).introduce(eq(2L), eq(1L), any(), eq(5L));
        verify(notifications).notify(2L, NotificationTypeCode.NEW_RECOMMENDATION, MemberModeCode.DATING, 1L, null);
        verifyNoMoreInteractions(notifications);
    }

    @Test
    @DisplayName("먼저 고른 회원을 소개할 수 없으면 AUTH-409-24")
    void memberUnavailable() {
        when(recommendationService.isRecommendable(me)).thenReturn(false);
        assertRejected(AuthErrorCode.MANUAL_MATCHING_MEMBER_UNAVAILABLE);
    }

    @Test
    @DisplayName("소개 조건에 맞지 않는 회원이면 AUTH-409-25")
    void notCandidate() {
        when(recommendationService.findManualCandidates(me, 2L)).thenReturn(List.of());
        assertRejected(AuthErrorCode.MANUAL_MATCHING_NOT_ALLOWED);
    }

    @Test
    @DisplayName("없는 회원과 관리자 계정은 404")
    void notFound() {
        for (String uuid : List.of("admin", "none")) {
            assertThatThrownBy(() -> service.create(ADMIN, new ManualMatchingDto.CreateRequest("user-1", uuid, "이유"))).isInstanceOf(UserNotFoundException.class);
        }
        assertThatThrownBy(() -> service.getCandidates(ADMIN, "none", 0, 20)).isInstanceOf(UserNotFoundException.class);
    }

    @Test
    @DisplayName("후보 목록: 점수 순서를 지키며 나누고, 마지막 뒤의 페이지는 비어 있다")
    void candidatePages() {
        List<RecommendationService.Candidate> three = LongStream.rangeClosed(2, 4).mapToObj(id -> candidate(profile(id))).toList();
        when(recommendationService.findManualCandidates(me, null)).thenReturn(three);
        when(recommendations.findBetween(1L, List.of(4L))).thenReturn(List.of(UserRecommendationEntity.create(4L, 1L, TODAY, 1, SCORE, 1L, false)));

        assertThat(service.getCandidates(ADMIN, "user-1", 0, 2).content()).extracting(ManualMatchingDto.CandidateResponse::userUuid).containsExactly("user-2", "user-3");
        assertThat(service.getCandidates(ADMIN, "user-1", 1, 2).content()).singleElement().satisfies(last -> {
            assertThat(last.userUuid()).isEqualTo("user-4");
            assertThat(last.introduced()).isTrue();
            assertThat(last.score().total()).isEqualTo(80);
        });
        assertThat(service.getCandidates(ADMIN, "user-1", 2, 2).content()).isEmpty();
    }

    @Test
    @DisplayName("매니저는 후보 조회, 소개, 기록 조회를 모두 할 수 없다 (403)")
    void adminOnly() {
        UserInfo manager = new UserInfo(8L, "manager", UserRoleCode.MANAGER, UserStatusCode.NORMAL, "10.0.0.1");
        assertThatThrownBy(() -> service.getCandidates(manager, "user-1", 0, 20)).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.create(manager, REQUEST)).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.getMatchings(manager, 0, 20)).isInstanceOf(ForbiddenException.class);
    }
}
