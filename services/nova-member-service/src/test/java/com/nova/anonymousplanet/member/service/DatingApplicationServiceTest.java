package com.nova.anonymousplanet.member.service;

import com.nova.anonymousplanet.client.account.AccountInternalDto;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.core.exception.category.ConflictException;
import com.nova.anonymousplanet.member.configuration.ServiceModeProperties;
import com.nova.anonymousplanet.member.constant.ApplicationStatusCode;
import com.nova.anonymousplanet.member.constant.RejectTypeCode;
import com.nova.anonymousplanet.member.dto.v1.SignupApprovalDto;
import com.nova.anonymousplanet.member.dto.v1.command.MemberCommand;
import com.nova.anonymousplanet.member.entity.MemberApplicationEntity;
import com.nova.anonymousplanet.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.member.repository.MemberApplicationRepository;
import com.nova.anonymousplanet.member.repository.UserProfileRepository;
import com.nova.anonymousplanet.member.support.FakeAccount;
import com.nova.anonymousplanet.member.support.FakeAccountClient;
import com.nova.anonymousplanet.security.context.UserInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("소개팅 신청과 심사 (DatingApplicationService)")
class DatingApplicationServiceTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-30T00:00:00Z"), ZoneOffset.UTC);
    private static final UserInfo MANAGER = new UserInfo(9L, "operator", UserRoleCode.MANAGER, UserStatusCode.NORMAL, "127.0.0.1");

    private final FakeAccountClient accounts = new FakeAccountClient(CLOCK);
    private final UserProfileRepository profiles = mock(UserProfileRepository.class);
    private final DatingItemService items = mock(DatingItemService.class);
    private final MemberApplicationRepository applications = mock(MemberApplicationRepository.class);
    private final List<MemberApplicationEntity> saved = new ArrayList<>();
    private final ApplicationItems applicationItems = new ApplicationItems(mock(com.nova.anonymousplanet.member.repository.UserProfileImageRepository.class),
            mock(com.nova.anonymousplanet.member.repository.UserHobbyRepository.class), mock(com.nova.anonymousplanet.member.repository.UserIntroductionRepository.class),
            mock(com.nova.anonymousplanet.member.repository.MemberApplicationRepository.class), mock(com.nova.anonymousplanet.member.storage.FileStorage.class));
    private final PreferenceService preferences = mock(PreferenceService.class);
    private final DatingApplicationService service = new DatingApplicationService(accounts, profiles,
            new ServiceModeService(new ServiceModeProperties(24, 31), profiles, items, CLOCK), items, mock(NotificationService.class), CLOCK, applications, applicationItems, new ReviewerAssigner(accounts, applications, CLOCK), preferences);
    private UserProfileEntity profile;

    @BeforeEach
    void setUp() {
        accounts.add(new FakeAccount(1L, "member"));
        MemberCommand.UserProfileCommand command = mock(MemberCommand.UserProfileCommand.class);
        when(command.birthDate()).thenReturn(LocalDate.of(2000, 1, 1));
        when(command.gender()).thenReturn(com.nova.anonymousplanet.core.constant.GenderCode.MALE);
        profile = UserProfileEntity.create(new AccountInternalDto.ProfileSource(1L, "member", UserStatusCode.NORMAL, null, null, "enc-city", "hash", "enc-district", null, null), command);
        when(profiles.findById(1L)).thenReturn(Optional.of(profile));
        when(profiles.findForUpdate(1L)).thenReturn(Optional.of(profile));
        when(profiles.findByUserUuidForUpdate("member")).thenReturn(Optional.of(profile));
        when(applications.save(any())).thenAnswer(call -> {
            saved.add(call.getArgument(0));
            return call.getArgument(0);
        });
        when(applications.findFirstByUserIdAndStageOrderByIdDesc(any(), any())).thenAnswer(call -> saved.isEmpty() ? Optional.empty() : Optional.of(saved.getLast()));
    }

    @Test
    @DisplayName("신청 → 취소 → 다시 신청 → 승인하면 소개팅이 켜지고, 승인된 신청은 다시 처리할 수 없다")
    void requestAndApprove() {
        assertThat(service.request(1L).status()).isEqualTo(ApplicationStatusCode.WAITING);
        assertThatThrownBy(() -> service.request(1L)).isInstanceOf(ConflictException.class);
        assertThat(service.cancel(1L).status()).isEqualTo(ApplicationStatusCode.CANCELLED);
        assertThatThrownBy(() -> service.approve(MANAGER, "member")).isInstanceOf(ConflictException.class);

        service.request(1L);
        service.approve(MANAGER, "member");

        assertThat(profile.isDatingEnabled()).isTrue();
        assertThat(service.getMine(1L).approved()).isTrue();
        assertThatThrownBy(() -> service.approve(MANAGER, "member")).isInstanceOf(ConflictException.class);
        assertThatThrownBy(() -> service.request(1L)).isInstanceOf(ConflictException.class);
    }

    @Test
    @DisplayName("반려하면 사유가 보이고 소개팅은 켜지지 않는다. 영구 반려를 올리면 회원에게는 심사 중이다")
    void reject() {
        service.request(1L);
        service.reject(MANAGER, "member", new SignupApprovalDto.RejectRequest("사진이 흐립니다", null, null, null));
        assertThat(service.getMine(1L)).satisfies(mine -> {
            assertThat(mine.status()).isEqualTo(ApplicationStatusCode.REJECTED);
            assertThat(mine.rejectedReason()).isEqualTo("사진이 흐립니다");
        });
        assertThat(profile.isDatingEnabled()).isFalse();

        service.request(1L);
        service.reject(MANAGER, "member", new SignupApprovalDto.RejectRequest("도용", RejectTypeCode.PERMANENT, "확인 요청", null));
        assertThat(service.getMine(1L).status()).isEqualTo(ApplicationStatusCode.WAITING);
        assertThat(accounts.signupBlocked).as("소개팅 반려는 가입을 막지 않는다").isEmpty();
    }

    @Test
    @DisplayName("이상형을 모두 고르지 않으면 신청할 수 없다")
    void preferenceRequired() {
        org.mockito.Mockito.doThrow(new com.nova.anonymousplanet.core.exception.category.BadRequestException(
                com.nova.anonymousplanet.member.exception.MemberErrorCode.PREFERENCE_INCOMPLETE)).when(preferences).requireAll(1L, com.nova.anonymousplanet.sample.constant.ServiceModeCode.DATE);

        assertThatThrownBy(() -> service.request(1L)).isInstanceOf(com.nova.anonymousplanet.core.exception.category.BadRequestException.class);
        assertThat(saved).isEmpty();
    }
}
