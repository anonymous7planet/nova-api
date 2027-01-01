package com.nova.anonymousplanet.auth.service;

import com.nova.anonymousplanet.auth.dto.v1.MemberAccountDto;
import com.nova.anonymousplanet.auth.exception.user.UserNotFoundException;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.core.exception.category.ConflictException;
import java.time.LocalDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.service
 * fileName : InternalAccountServiceTest
 * author : Jinhong Min
 * date : 2026-12-28
 * description : 다른 서비스가 부르는 계정 변경의 확인 규칙
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-28      Jinhong Min      최초 생성
 * ==============================================
 */
class InternalAccountServiceTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 28, 10, 0);

    private final MemberAccountService accounts = mock(MemberAccountService.class);
    private final com.nova.anonymousplanet.messaging.producer.EmailEventProducer emails = mock(com.nova.anonymousplanet.messaging.producer.EmailEventProducer.class);
    private final com.nova.anonymousplanet.auth.repository.UserRepository users = mock(com.nova.anonymousplanet.auth.repository.UserRepository.class);
    private final InternalAccountService service = new InternalAccountService(accounts, emails, users,
            mock(com.nova.anonymousplanet.persistence.crypto.EncryptionProvider.class));

    @Test
    @DisplayName("심사자 목록은 사용 중인 계정만 준다")
    void reviewers() {
        var active = mock(com.nova.anonymousplanet.auth.entity.UserEntity.class);
        org.mockito.Mockito.when(active.getStatus()).thenReturn(UserStatusCode.NORMAL);
        org.mockito.Mockito.when(active.getLoginId()).thenReturn("manager01");
        var suspended = mock(com.nova.anonymousplanet.auth.entity.UserEntity.class);
        org.mockito.Mockito.when(suspended.getStatus()).thenReturn(UserStatusCode.SUSPENDED);
        org.mockito.Mockito.when(users.findAllByRoleInAndStatusNotOrderById(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any()))
                .thenReturn(java.util.List.of(active, suspended));

        org.assertj.core.api.Assertions.assertThat(service.getReviewers().reviewers()).extracting(r -> r.loginId()).containsExactly("manager01");
    }

    @Test
    @DisplayName("가입 심사 결과 메일: 계정의 주소로 승인·반려를 보내고, 개인정보를 지워 주소가 없으면 보내지 않는다")
    void reviewMail() {
        var account = mock(com.nova.anonymousplanet.auth.dto.v1.AccountDto.AccountResponse.class);
        org.mockito.Mockito.when(accounts.getAccount(1L)).thenReturn(account);
        service.sendReviewMail(1L, true, null);
        org.mockito.Mockito.verifyNoInteractions(emails);

        org.mockito.Mockito.when(account.email()).thenReturn("a@example.com");
        service.sendReviewMail(1L, true, null);
        service.sendReviewMail(1L, false, "사유");
        org.mockito.Mockito.verify(emails).send("a@example.com", com.nova.anonymousplanet.auth.messaging.AuthEmail.SIGNUP_APPROVED, java.util.Map.of());
        org.mockito.Mockito.verify(emails).send("a@example.com", com.nova.anonymousplanet.auth.messaging.AuthEmail.SIGNUP_REJECTED, java.util.Map.of("reason", "사유"));
    }

    @Test
    @DisplayName("정지하고 로그아웃한다. 로그아웃에 실패하면 예외가 나가 정지도 취소된다")
    void suspend() {
        account(UserRoleCode.USER, UserStatusCode.NORMAL, null, null);
        service.suspend(1L, "욕설", NOW, null);
        var order = inOrder(accounts);
        order.verify(accounts).suspend(1L, "욕설", NOW, null);
        order.verify(accounts).logoutAll("member");

        doThrow(new IllegalStateException("Redis 꺼짐")).when(accounts).logoutAll("member");
        assertThatThrownBy(() -> service.suspend(1L, "욕설", NOW, null)).hasMessage("Redis 꺼짐");
    }

    @Test
    @DisplayName("탈퇴한 회원은 정지할 수 없다 (탈퇴가 풀리지 않게)")
    void suspendWithdrawn() {
        account(UserRoleCode.USER, UserStatusCode.WITHDRAWN, NOW, null);
        assertThatThrownBy(() -> service.suspend(1L, "욕설", NOW, null)).isInstanceOf(ConflictException.class);
        verify(accounts, never()).suspend(anyLong(), anyString(), any(), any());
    }

    @ParameterizedTest
    @EnumSource(value = UserRoleCode.class, names = "USER", mode = EnumSource.Mode.EXCLUDE)
    @DisplayName("관리자 계정은 어떤 것도 바꿀 수 없다 (404)")
    void adminAccount(UserRoleCode role) {
        account(role, UserStatusCode.NORMAL, null, null);
        assertThatThrownBy(() -> service.suspend(1L, "욕설", NOW, null)).isInstanceOf(UserNotFoundException.class);
        assertThatThrownBy(() -> service.resume(1L)).isInstanceOf(UserNotFoundException.class);
        assertThatThrownBy(() -> service.approve(1L)).isInstanceOf(UserNotFoundException.class);
        assertThatThrownBy(() -> service.increaseReportCount(1L)).isInstanceOf(UserNotFoundException.class);
        assertThatThrownBy(() -> service.purge(1L, NOW, true, NOW)).isInstanceOf(UserNotFoundException.class);
        verify(accounts, never()).logoutAll(any());
        verify(accounts, never()).purge(any(), any());
    }

    @ParameterizedTest
    @EnumSource(UserStatusCode.class)
    @DisplayName("해제는 정지한 회원만, 승인은 승인 대기 회원만 바꾼다. 이미 정상이면 그대로 두고, 나머지는 409")
    void resumeAndApprove(UserStatusCode status) {
        account(UserRoleCode.USER, status, null, null);
        check(status, UserStatusCode.SUSPENDED, () -> service.resume(1L), () -> verify(accounts).resume(1L), () -> verify(accounts, never()).resume(any()));
        check(status, UserStatusCode.PENDING, () -> service.approve(1L), () -> verify(accounts).approveRegistration(1L), () -> verify(accounts, never()).approveRegistration(any()));
    }

    private static void check(UserStatusCode status, UserStatusCode from, Runnable call, Runnable changed, Runnable notChanged) {
        if (status == from) {
            call.run();
            changed.run();
            return;
        }
        if (status == UserStatusCode.NORMAL) {
            call.run();
        } else {
            assertThatThrownBy(call::run).isInstanceOf(ConflictException.class);
        }
        notChanged.run();
    }

    @Test
    @DisplayName("개인정보 삭제: 기준 시각보다 먼저 탈퇴한 회원만. 같은 시각이거나 탈퇴하지 않았으면 409")
    void purgeOnlyWithdrawn() {
        account(UserRoleCode.USER, UserStatusCode.WITHDRAWN, NOW, null);
        assertThatThrownBy(() -> service.purge(1L, NOW, true, NOW)).isInstanceOf(ConflictException.class);
        account(UserRoleCode.USER, UserStatusCode.SUSPENDED, null, null);
        assertThatThrownBy(() -> service.purge(1L, NOW, true, NOW)).isInstanceOf(ConflictException.class);
        verify(accounts, never()).purge(any(), any());
        verify(accounts, never()).releaseIdentity(any());

        account(UserRoleCode.USER, UserStatusCode.WITHDRAWN, NOW.minusSeconds(1), null);
        service.purge(1L, NOW, false, NOW);
        verify(accounts).purge(1L, NOW);
        verify(accounts, never()).releaseIdentity(any());
    }

    @Test
    @DisplayName("이미 개인정보를 지운 회원이면 재가입 막는 해시만 지운다")
    void releaseOnly() {
        account(UserRoleCode.USER, UserStatusCode.WITHDRAWN, NOW.minusDays(200), NOW.minusDays(10));
        service.purge(1L, NOW, true, NOW);
        verify(accounts, never()).purge(any(), any());
        verify(accounts).releaseIdentity(1L);
    }

    private void account(UserRoleCode role, UserStatusCode status, LocalDateTime withdrawnAt, LocalDateTime purgedAt) {
        when(accounts.lock(1L)).thenReturn(new MemberAccountDto.State(1L, "member", role, status, null, null, withdrawnAt, purgedAt));
    }
}
