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

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.service
 * fileName : MatchApplicationServiceTest
 * author : Jinhong Min
 * date : 2027-01-02
 * description : 맞선 신청·승인 규칙
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2027-01-02      Jinhong Min      최초 생성
 * ==============================================
 */
class MatchApplicationServiceTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-30T00:00:00Z"), ZoneOffset.UTC);
    private static final UserInfo MANAGER = new UserInfo(9L, "operator", UserRoleCode.SYSTEM, UserStatusCode.NORMAL, "127.0.0.1");

    private final FakeAccountClient accounts = new FakeAccountClient(CLOCK);
    private final UserProfileRepository profiles = mock(UserProfileRepository.class);
    private final DatingItemService items = mock(DatingItemService.class);
    private final MemberApplicationRepository applications = mock(MemberApplicationRepository.class);
    private final List<MemberApplicationEntity> saved = new ArrayList<>();
    private final ApplicationItems applicationItems = new ApplicationItems(mock(com.nova.anonymousplanet.member.repository.UserProfileImageRepository.class),
            mock(com.nova.anonymousplanet.member.repository.UserHobbyRepository.class), mock(com.nova.anonymousplanet.member.repository.UserIntroductionRepository.class),
            mock(com.nova.anonymousplanet.member.repository.MemberApplicationRepository.class), mock(com.nova.anonymousplanet.member.storage.FileStorage.class));
    private final PreferenceService preferences = mock(PreferenceService.class);
    private final MatchApplicationService service = new MatchApplicationService(accounts, profiles,
            new ServiceModeService(new ServiceModeProperties(24, 31), profiles, items, CLOCK), items, mock(NotificationService.class), CLOCK, applications, applicationItems, new ReviewerAssigner(accounts, applications, CLOCK), preferences, true);
    private UserProfileEntity profile;

    @BeforeEach
    void setUp() {
        accounts.add(new FakeAccount(1L, "member"));
        MemberCommand.UserProfileCommand command = mock(MemberCommand.UserProfileCommand.class);
        when(command.birthDate()).thenReturn(LocalDate.of(1998, 1, 1));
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
    @DisplayName("신청하는 즉시 소개팅이 멈추고 친구찾기가 켜진다. 승인하면 맞선이 켜진다")
    void requestAndApprove() {
        profile.approveDating(java.time.LocalDateTime.now(CLOCK));
        profile.changeMode(com.nova.anonymousplanet.member.constant.MemberModeCode.FRIEND, false);

        assertThat(service.request(1L).status()).isEqualTo(ApplicationStatusCode.WAITING);
        assertThat(profile.isDatingEnabled()).isFalse();
        assertThat(profile.isFriendEnabled()).isTrue();

        service.approve(MANAGER, "member");

        assertThat(profile.isMatchApproved()).isTrue();
        assertThat(profile.isDatingEnabled()).isTrue();
        assertThat(profile.getServiceMode()).isEqualTo(com.nova.anonymousplanet.sample.constant.ServiceModeCode.MATCH);
        assertThatThrownBy(() -> service.request(1L)).isInstanceOf(ConflictException.class);
    }

    @Test
    @DisplayName("신청을 닫아 두면 409(MEMBER-409-30)이고 소개팅은 그대로다")
    void closed() {
        MatchApplicationService closed = new MatchApplicationService(accounts, profiles,
                new ServiceModeService(new ServiceModeProperties(24, 31), profiles, items, CLOCK), items, mock(NotificationService.class), CLOCK,
                applications, applicationItems, new ReviewerAssigner(accounts, applications, CLOCK), preferences, false);
        profile.approveDating(java.time.LocalDateTime.now(CLOCK));

        assertThatThrownBy(() -> closed.request(1L)).isInstanceOf(ConflictException.class);
        assertThat(profile.isDatingEnabled()).isTrue();
    }
}
