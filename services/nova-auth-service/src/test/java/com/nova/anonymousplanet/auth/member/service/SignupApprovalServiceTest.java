package com.nova.anonymousplanet.auth.member.service;

import com.nova.anonymousplanet.auth.service.MemberAccountService;
import com.nova.anonymousplanet.auth.member.configuration.ServiceModeProperties;
import com.nova.anonymousplanet.auth.entity.UserEntity;
import com.nova.anonymousplanet.auth.exception.AuthErrorCode;
import com.nova.anonymousplanet.auth.exception.user.UserNotFoundException;
import com.nova.anonymousplanet.auth.member.constant.SignupApprovalCode;
import com.nova.anonymousplanet.auth.member.dto.v1.command.MemberCommand;
import com.nova.anonymousplanet.auth.member.entity.SignupLimitEntity;
import com.nova.anonymousplanet.auth.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.auth.member.repository.SignupLimitRepository;
import com.nova.anonymousplanet.auth.member.repository.UserProfileRepository;
import com.nova.anonymousplanet.auth.repository.UserRepository;
import com.nova.anonymousplanet.auth.service.TokenService;
import com.nova.anonymousplanet.core.constant.LoginProviderCode;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.core.constant.YesNoCode;
import com.nova.anonymousplanet.core.exception.category.ConflictException;
import com.nova.anonymousplanet.core.exception.category.ForbiddenException;
import com.nova.anonymousplanet.security.context.UserInfo;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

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
 * fileName : SignupApprovalServiceTest
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 가입 승인제 단위 테스트
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
class SignupApprovalServiceTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 25, 10, 0);
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-25T10:00:00Z"), ZoneOffset.UTC);
    private static final UserInfo MANAGER = operator(UserRoleCode.MANAGER);

    private final SignupLimitRepository settings = mock(SignupLimitRepository.class);
    private final UserRepository users = mock(UserRepository.class);
    private final UserProfileRepository profiles = mock(UserProfileRepository.class);
    private final TokenService tokenService = mock(TokenService.class);
    private final NotificationService notifications = mock(NotificationService.class);
    private final SignupApprovalService service = new SignupApprovalService(settings, new MemberAccountService(users, null, tokenService, null, null, null), profiles,
            new ServiceModeService(new ServiceModeProperties(24, 31), profiles, mock(DatingItemService.class), CLOCK), notifications, CLOCK);
    private final SignupLimitEntity setting = SignupLimitEntity.of(null, null, null, null);
    private UserEntity user;
    private UserProfileEntity profile;

    @BeforeEach
    void setUp() {
        user = UserEntity.createUser("member", "e", "p", null, "encoded", LoginProviderCode.LOCAL, UserRoleCode.USER,
                YesNoCode.YES, YesNoCode.YES, YesNoCode.NO, YesNoCode.NO);
        user.waitForApproval();
        profile = UserProfileEntity.create(new com.nova.anonymousplanet.auth.dto.v1.MemberAccountDto.Created(1L, "member", UserStatusCode.PENDING, null, null, "enc-city", "hash", "enc-district", null, null), mock(MemberCommand.UserProfileCommand.class));
        profile.waitForApproval();
        when(settings.findById(SignupLimitEntity.ID)).thenReturn(Optional.of(setting));
        when(settings.findForUpdate()).thenReturn(Optional.of(setting));
        when(users.findByUuidForUpdate("member")).thenReturn(Optional.of(user));
        when(users.findForUpdate(any())).thenReturn(Optional.of(user));
        when(profiles.findById(any())).thenReturn(Optional.of(profile));
    }

    @Test
    @DisplayName("처음에는 꺼져 있고, 관리자 이상만 켜고 끈다")
    void setting() {
        assertThat(service.isRequired()).isFalse();
        assertThatThrownBy(() -> service.changeSetting(MANAGER, true)).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.changeSetting(null, true)).isInstanceOf(ForbiddenException.class);
        assertThat(service.isRequired()).isFalse();

        assertThat(service.changeSetting(operator(UserRoleCode.ADMIN), true).required()).isTrue();
        assertThat(service.isRequired()).isTrue();
        assertThat(service.changeSetting(operator(UserRoleCode.SYSTEM), false).required()).isFalse();
        assertThat(service.isRequired()).isFalse();
    }

    @Test
    @DisplayName("승인하면 정상 회원·친구 모드가 되고 모든 기기에서 로그아웃된다")
    void approve() {
        assertThat(service.getMyApproval(1L).approval()).isEqualTo(SignupApprovalCode.WAITING);

        service.approve(MANAGER, "member");

        assertThat(user.getStatus()).isEqualTo(UserStatusCode.NORMAL);
        assertThat(profile.getServiceMode().getCode()).isEqualTo("DATE");
        assertThat(service.getMyApproval(1L).approval()).isEqualTo(SignupApprovalCode.APPROVED);
        verify(tokenService).logoutAll("member");
    }

    @Test
    @DisplayName("반려하면 사유가 남고 대기 상태는 그대로다. 다시 신청하면 사유가 지워진다")
    void rejectAndReapply() {
        service.reject(MANAGER, "member", "  사진을 바꿔 주세요 ");

        assertThat(user.getStatus()).isEqualTo(UserStatusCode.PENDING);
        assertThat(service.getMyApproval(1L)).satisfies(my -> {
            assertThat(my.approval()).isEqualTo(SignupApprovalCode.REJECTED);
            assertThat(my.rejectedReason()).isEqualTo("사진을 바꿔 주세요");
            assertThat(my.rejectedAt()).isEqualTo(NOW);
        });
        verify(tokenService, never()).logoutAll(any());

        assertThat(service.reapply(1L)).satisfies(my -> {
            assertThat(my.approval()).isEqualTo(SignupApprovalCode.WAITING);
            assertThat(my.rejectedReason()).isNull();
            assertThat(my.rejectedAt()).isNull();
        });
    }

    @Test
    @DisplayName("반려한 회원도 승인할 수 있고, 승인하면 반려 사유를 지운다")
    void approveRejected() {
        service.reject(MANAGER, "member", "사유");
        service.approve(MANAGER, "member");

        assertThat(user.getStatus()).isEqualTo(UserStatusCode.NORMAL);
        assertThat(profile.getRejectedReason()).isNull();
        assertThat(profile.getRejectedAt()).isNull();
    }

    @Test
    @DisplayName("승인된 회원은 다시 승인·반려할 수 없고(409), 다시 신청해도 바뀌지 않는다")
    void notWaiting() {
        service.approve(MANAGER, "member");

        assertThatThrownBy(() -> service.approve(MANAGER, "member")).isInstanceOfSatisfying(ConflictException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(AuthErrorCode.SIGNUP_NOT_WAITING));
        assertThatThrownBy(() -> service.reject(MANAGER, "member", "사유")).isInstanceOf(ConflictException.class);
        assertThat(service.reapply(1L).approval()).isEqualTo(SignupApprovalCode.APPROVED);
        assertThat(user.getStatus()).isEqualTo(UserStatusCode.NORMAL);
    }

    @ParameterizedTest
    @EnumSource(value = UserRoleCode.class, names = "USER", mode = EnumSource.Mode.EXCLUDE)
    @DisplayName("관리자 계정, 없거나 탈퇴한 회원은 404")
    void notFound(UserRoleCode role) {
        UserEntity admin = mock(UserEntity.class);
        when(admin.getRole()).thenReturn(role);
        when(admin.getStatus()).thenReturn(UserStatusCode.PENDING);
        when(users.findByUuidForUpdate("admin")).thenReturn(Optional.of(admin));
        assertThatThrownBy(() -> service.approve(MANAGER, "admin")).isInstanceOf(UserNotFoundException.class);
        assertThatThrownBy(() -> service.approve(MANAGER, "none")).isInstanceOf(UserNotFoundException.class);

        user.withdraw(NOW);
        assertThatThrownBy(() -> service.approve(MANAGER, "member")).isInstanceOf(UserNotFoundException.class);
        assertThat(user.getStatus()).isEqualTo(UserStatusCode.WITHDRAWN);
    }

    private static UserInfo operator(UserRoleCode role) {
        return new UserInfo(9L, "operator", role, UserStatusCode.NORMAL, "127.0.0.1");
    }
}
