package com.nova.anonymousplanet.auth.member.service;

import com.nova.anonymousplanet.core.exception.category.ConflictException;
import com.nova.anonymousplanet.core.exception.category.ForbiddenException;
import com.nova.anonymousplanet.security.context.UserInfo;
import com.nova.anonymousplanet.core.constant.YesNoCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.LoginProviderCode;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.nova.anonymousplanet.auth.entity.UserEntity;
import com.nova.anonymousplanet.auth.exception.user.UserNotFoundException;
import com.nova.anonymousplanet.auth.service.AccountEvent;
import com.nova.anonymousplanet.auth.repository.UserRepository;
import com.nova.anonymousplanet.auth.service.InternalAccountService;
import com.nova.anonymousplanet.auth.service.LocalAccountInternalClient;
import com.nova.anonymousplanet.auth.service.MemberAccountService;
import com.nova.anonymousplanet.auth.service.TokenService;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.util.ReflectionTestUtils;

@DisplayName("관리자 회원 정지·해제 (AdminMemberService)")
class AdminSuspensionTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 24, 9, 0);
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-24T09:00:00Z"), ZoneOffset.UTC);
    private static final UserInfo ADMIN = operator(UserRoleCode.ADMIN);

    private final UserRepository userRepository = mock(UserRepository.class);
    private final TokenService tokenService = mock(TokenService.class);
    private final ApplicationEventPublisher eventPublisher = mock(ApplicationEventPublisher.class);
    private final MemberAccountService accounts = new MemberAccountService(userRepository, null, tokenService, null, eventPublisher, null);
    private final AdminMemberService service = new AdminMemberService(null, null, null, null,
            new LocalAccountInternalClient(accounts, new InternalAccountService(accounts), CLOCK), null, CLOCK);
    private UserEntity member;

    @BeforeEach
    void setUp() {
        member = UserEntity.createUser("member", "e", "p", null, "encoded", LoginProviderCode.LOCAL, UserRoleCode.USER,
                YesNoCode.YES, YesNoCode.YES, YesNoCode.NO, YesNoCode.NO);
        member.approveRegistration();
        ReflectionTestUtils.setField(member, "id", 9L);
        register(member);
    }

    private void register(UserEntity user) {
        when(userRepository.findByUuidForUpdate(user.getUuid())).thenReturn(Optional.of(user));
        when(userRepository.findForUpdate(user.getId())).thenReturn(Optional.of(user));
    }

    private static UserInfo operator(UserRoleCode role) {
        return new UserInfo(1L, "admin", role, UserStatusCode.NORMAL, "127.0.0.1");
    }

    @Test
    @DisplayName("정지하면 사유·일시를 남기고 모든 기기를 로그아웃하며, 해제하면 지우고 정상으로 돌린다")
    void suspendAndResume() {
        service.suspend(operator(UserRoleCode.SYSTEM), member.getUuid(), " 욕설 신고 ");

        assertThat(member.getStatus()).isEqualTo(UserStatusCode.SUSPENDED);
        assertThat(member.getIsActive()).isEqualTo(YesNoCode.NO);
        assertThat(member.getSuspendedReason()).isEqualTo("욕설 신고");
        assertThat(member.getSuspendedAt()).isEqualTo(NOW);
        verify(tokenService).logoutAll(member.getUuid());

        service.resume(ADMIN, member.getUuid());

        assertThat(member.getStatus()).isEqualTo(UserStatusCode.NORMAL);
        assertThat(member.getIsActive()).isEqualTo(YesNoCode.YES);
        assertThat(member.getSuspendedReason()).isNull();
        assertThat(member.getSuspendedAt()).isNull();
        assertThat(member.getPassword()).isEqualTo("encoded");
    }

    @Test
    @DisplayName("승인 대기 회원은 정지할 수 없다 (정지를 풀면 승인 없이 정상이 되므로)")
    void cannotSuspendWaitingMember() {
        member.waitForApproval();

        assertThatThrownBy(() -> service.suspend(ADMIN, member.getUuid(), "사유"))
                .isInstanceOf(ConflictException.class);
        service.resume(ADMIN, member.getUuid());

        assertThat(member.getStatus()).isEqualTo(UserStatusCode.PENDING);
        verifyNoInteractions(tokenService);
    }

    @Test
    @DisplayName("매니저·분석가는 403이고 조회도 하지 않는다")
    void onlySuperAdmin() {
        UserInfo manager = operator(UserRoleCode.MANAGER);
        assertThatThrownBy(() -> service.suspend(manager, member.getUuid(), "사유")).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.resume(manager, "member")).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.suspend(operator(UserRoleCode.ANALYST), member.getUuid(), "사유")).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.suspend(null, member.getUuid(), "사유")).isInstanceOf(ForbiddenException.class);
        verifyNoInteractions(tokenService);
        verify(userRepository, never()).findByUuidForUpdate(any());
    }

    @Test
    @DisplayName("없는 회원·관리자 계정·탈퇴한 회원은 404이고, 승인 대기 회원은 해제로 정상이 되지 않는다")
    void rejected() {
        when(userRepository.findByUuidForUpdate("manager")).thenReturn(Optional.of(
                UserEntity.createAdminUser("manager", "planet02", "encoded", UserRoleCode.MANAGER)));
        assertThatThrownBy(() -> service.suspend(ADMIN, "nobody", "사유")).isInstanceOf(UserNotFoundException.class);
        assertThatThrownBy(() -> service.suspend(ADMIN, "manager", "사유")).isInstanceOf(UserNotFoundException.class);

        UserEntity pending = mock(UserEntity.class);
        when(pending.getRole()).thenReturn(UserRoleCode.USER);
        when(pending.getStatus()).thenReturn(UserStatusCode.PENDING);
        when(userRepository.findByUuidForUpdate("pending")).thenReturn(Optional.of(pending));
        service.resume(ADMIN, "pending");
        verify(pending, never()).resume();

        member.withdraw(NOW);
        assertThatThrownBy(() -> service.resume(ADMIN, member.getUuid())).isInstanceOf(UserNotFoundException.class);
        assertThat(member.getStatus()).as("탈퇴한 회원을 되살리지 않는다").isEqualTo(UserStatusCode.WITHDRAWN);
        verify(tokenService, never()).logoutAll(any());
    }

    @Test
    @DisplayName("정지·해제하면 바뀐 상태를 알리고, 바뀐 것이 없으면 알리지 않는다")
    void publishStatus() {
        service.resume(ADMIN, member.getUuid());
        verifyNoInteractions(eventPublisher);

        service.suspend(ADMIN, member.getUuid(), "욕설");
        verify(eventPublisher).publishEvent(new AccountEvent.StatusChanged(9L, UserStatusCode.SUSPENDED, null));
        service.resume(ADMIN, member.getUuid());
        verify(eventPublisher).publishEvent(new AccountEvent.StatusChanged(9L, UserStatusCode.NORMAL, null));
    }
}
