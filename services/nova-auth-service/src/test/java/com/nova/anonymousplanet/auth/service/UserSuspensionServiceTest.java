package com.nova.anonymousplanet.auth.service;

import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import com.nova.anonymousplanet.auth.entity.UserEntity;
import com.nova.anonymousplanet.auth.exception.user.UserNotFoundException;
import com.nova.anonymousplanet.auth.repository.UserRepository;
import com.nova.anonymousplanet.core.constant.LoginProviderCode;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.core.constant.YesNoCode;
import com.nova.anonymousplanet.core.exception.category.ForbiddenException;
import com.nova.anonymousplanet.security.context.UserInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.service
 * fileName : UserSuspensionServiceTest
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 일반 회원 이용 정지·해제 단위 테스트
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
class UserSuspensionServiceTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 24, 9, 0);
    private static final UserInfo ADMIN = operator(UserRoleCode.ADMIN);

    private final UserRepository userRepository = mock(UserRepository.class);
    private final TokenService tokenService = mock(TokenService.class);
    private final ApplicationEventPublisher eventPublisher = mock(ApplicationEventPublisher.class);
    private final UserSuspensionService service = new UserSuspensionService(userRepository, tokenService, eventPublisher,
            Clock.fixed(Instant.parse("2026-12-24T09:00:00Z"), ZoneOffset.UTC));
    private UserEntity member;

    @BeforeEach
    void setUp() {
        member = UserEntity.createUser("member", "e", "p", null, "encoded", LoginProviderCode.LOCAL, UserRoleCode.USER,
                YesNoCode.YES, YesNoCode.YES, YesNoCode.NO, YesNoCode.NO);
        member.approveRegistration();
        when(userRepository.findByUuid("member")).thenReturn(Optional.of(member));
    }

    private static UserInfo operator(UserRoleCode role) {
        return new UserInfo(1L, "admin", role, UserStatusCode.NORMAL, "127.0.0.1");
    }

    @Test
    @DisplayName("정지하면 사유·일시를 남기고 모든 기기를 로그아웃하며, 해제하면 지우고 정상으로 돌린다")
    void suspendAndResume() {
        service.suspend(operator(UserRoleCode.SYSTEM), "member", " 욕설 신고 ");

        assertThat(member.getStatus()).isEqualTo(UserStatusCode.SUSPENDED);
        assertThat(member.getIsActive()).isEqualTo(YesNoCode.NO);
        assertThat(member.getSuspendedReason()).isEqualTo("욕설 신고");
        assertThat(member.getSuspendedAt()).isEqualTo(NOW);
        verify(tokenService).logoutAll("member");

        service.resume(ADMIN, "member");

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

        assertThatThrownBy(() -> service.suspend(ADMIN, "member", "사유"))
                .isInstanceOf(com.nova.anonymousplanet.core.exception.category.ConflictException.class);
        service.resume(ADMIN, "member");

        assertThat(member.getStatus()).isEqualTo(UserStatusCode.PENDING);
        verifyNoInteractions(tokenService);
    }

    @Test
    @DisplayName("매니저·분석가는 403이고 조회도 하지 않는다")
    void onlySuperAdmin() {
        UserInfo manager = operator(UserRoleCode.MANAGER);
        assertThatThrownBy(() -> service.suspend(manager, "member", "사유")).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.resume(manager, "member")).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.suspend(operator(UserRoleCode.ANALYST), "member", "사유")).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.suspend(null, "member", "사유")).isInstanceOf(ForbiddenException.class);
        verifyNoInteractions(tokenService);
        verify(userRepository, never()).findByUuid(any());
    }

    @Test
    @DisplayName("없는 회원·관리자 계정·탈퇴한 회원은 404이고, 승인 대기 회원은 해제로 정상이 되지 않는다")
    void rejected() {
        when(userRepository.findByUuid("manager")).thenReturn(Optional.of(
                UserEntity.createAdminUser("manager", "planet02", "encoded", UserRoleCode.MANAGER)));
        assertThatThrownBy(() -> service.suspend(ADMIN, "nobody", "사유")).isInstanceOf(UserNotFoundException.class);
        assertThatThrownBy(() -> service.suspend(ADMIN, "manager", "사유")).isInstanceOf(UserNotFoundException.class);

        UserEntity pending = mock(UserEntity.class);
        when(pending.getRole()).thenReturn(UserRoleCode.USER);
        when(pending.getStatus()).thenReturn(UserStatusCode.PENDING);
        when(userRepository.findByUuid("pending")).thenReturn(Optional.of(pending));
        service.resume(ADMIN, "pending");
        verify(pending, never()).resume();

        member.withdraw(NOW);
        assertThatThrownBy(() -> service.resume(ADMIN, "member")).isInstanceOf(UserNotFoundException.class);
        assertThat(member.getStatus()).as("탈퇴한 회원을 되살리지 않는다").isEqualTo(UserStatusCode.WITHDRAWN);
        verify(tokenService, never()).logoutAll(any());
    }

    @Test
    @DisplayName("정지·해제하면 바뀐 상태를 알리고, 바뀐 것이 없으면 알리지 않는다")
    void publishStatus() {
        service.resume(ADMIN, "member");
        verifyNoInteractions(eventPublisher);

        service.suspend(ADMIN, "member", "욕설");
        verify(eventPublisher).publishEvent(new AccountEvent.StatusChanged(null, UserStatusCode.SUSPENDED, null));
        service.resume(ADMIN, "member");
        verify(eventPublisher).publishEvent(new AccountEvent.StatusChanged(null, UserStatusCode.NORMAL, null));
    }

    @Test
    @DisplayName("기간이 끝난 정지를 풀 때마다 알린다")
    void releaseExpired() {
        member.suspendUntil("욕설", NOW.minusDays(8), NOW);
        when(userRepository.findExpiredSuspensions(UserStatusCode.SUSPENDED, NOW)).thenReturn(List.of(member));

        service.releaseExpired();

        assertThat(member.getStatus()).isEqualTo(UserStatusCode.NORMAL);
        assertThat(member.getSuspendedUntil()).isNull();
        verify(eventPublisher).publishEvent(new AccountEvent.StatusChanged(null, UserStatusCode.NORMAL, null));
    }
}
