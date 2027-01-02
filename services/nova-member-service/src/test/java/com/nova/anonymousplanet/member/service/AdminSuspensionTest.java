package com.nova.anonymousplanet.member.service;

import com.nova.anonymousplanet.member.support.FakeAccount;
import com.nova.anonymousplanet.member.support.FakeAccountClient;
import com.nova.anonymousplanet.core.exception.category.ConflictException;
import com.nova.anonymousplanet.core.exception.category.ForbiddenException;
import com.nova.anonymousplanet.security.context.UserInfo;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.nova.anonymousplanet.member.exception.user.UserNotFoundException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("관리자 회원 정지·해제 (AdminMemberService)")
class AdminSuspensionTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 24, 9, 0);
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-24T09:00:00Z"), ZoneOffset.UTC);
    private static final UserInfo ADMIN = operator(UserRoleCode.ADMIN);

    private final FakeAccountClient accounts = new FakeAccountClient(CLOCK);
    private final AdminMemberService service = new AdminMemberService(null, null, null, null, null, accounts, null, CLOCK, null, null);
    private FakeAccount member;

    @BeforeEach
    void setUp() {
        member = accounts.add(new FakeAccount(9L, "member"));
    }

    private static UserInfo operator(UserRoleCode role) {
        return new UserInfo(1L, "admin", role, UserStatusCode.NORMAL, "127.0.0.1");
    }

    @Test
    @DisplayName("정지하면 사유·일시를 auth 에 넘기고, 해제하면 정상으로 돌린다")
    void suspendAndResume() {
        service.suspend(operator(UserRoleCode.SYSTEM), member.getUuid(), " 욕설 신고 ");

        assertThat(member.getStatus()).isEqualTo(UserStatusCode.SUSPENDED);
        assertThat(member.getSuspendedReason()).isEqualTo("욕설 신고");
        assertThat(member.getSuspendedAt()).isEqualTo(NOW);
        assertThat(member.getSuspendedUntil()).isNull();

        service.resume(ADMIN, member.getUuid());

        assertThat(member.getStatus()).isEqualTo(UserStatusCode.NORMAL);
        assertThat(accounts.loggedOut).hasSize(2);
    }

    @Test
    @DisplayName("승인 대기 회원은 정지할 수 없고, 해제로 정상이 되지 않는다")
    void cannotSuspendWaitingMember() {
        member.waitForApproval();

        assertThatThrownBy(() -> service.suspend(ADMIN, member.getUuid(), "사유"))
                .isInstanceOf(ConflictException.class);
        service.resume(ADMIN, member.getUuid());

        assertThat(member.getStatus()).isEqualTo(UserStatusCode.PENDING);
        assertThat(accounts.loggedOut).isEmpty();
    }

    @Test
    @DisplayName("매니저·분석가는 403이다")
    void onlyAdmin() {
        UserInfo manager = operator(UserRoleCode.MANAGER);
        assertThatThrownBy(() -> service.suspend(manager, member.getUuid(), "사유")).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.resume(manager, "member")).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.suspend(operator(UserRoleCode.ANALYST), member.getUuid(), "사유")).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.suspend(null, member.getUuid(), "사유")).isInstanceOf(ForbiddenException.class);
        assertThat(member.getStatus()).isEqualTo(UserStatusCode.NORMAL);
    }

    @Test
    @DisplayName("없는 회원·관리자 계정·탈퇴한 회원은 404")
    void rejected() {
        accounts.add(new FakeAccount(2L, "manager")).changeRole(UserRoleCode.MANAGER);
        assertThatThrownBy(() -> service.suspend(ADMIN, "nobody", "사유")).isInstanceOf(UserNotFoundException.class);
        assertThatThrownBy(() -> service.suspend(ADMIN, "manager", "사유")).isInstanceOf(UserNotFoundException.class);

        member.withdraw(NOW);
        assertThatThrownBy(() -> service.resume(ADMIN, member.getUuid())).isInstanceOf(UserNotFoundException.class);
        assertThat(member.getStatus()).as("탈퇴한 회원을 되살리지 않는다").isEqualTo(UserStatusCode.WITHDRAWN);
    }
}
