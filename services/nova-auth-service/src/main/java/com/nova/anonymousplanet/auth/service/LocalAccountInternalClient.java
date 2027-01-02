package com.nova.anonymousplanet.auth.service;

import java.time.LocalDate;
import java.util.Objects;
import java.util.Map;
import java.util.List;
import com.nova.anonymousplanet.auth.exception.user.UserNotFoundException;
import com.nova.anonymousplanet.auth.dto.v1.AccountDto;
import com.nova.anonymousplanet.auth.dto.v1.MemberAccountDto;
import com.nova.anonymousplanet.client.account.AccountInternalClient;
import com.nova.anonymousplanet.client.account.AccountInternalDto;
import com.nova.anonymousplanet.core.constant.error.CommonErrorCode;
import com.nova.anonymousplanet.core.exception.category.UnauthorizedException;
import com.nova.anonymousplanet.security.context.UserContext;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Collection;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 내부 계정 API 를 HTTP 없이 처리한다. 회원 코드는 {@link AccountInternalClient} 만 쓰므로,
 * 회원 코드를 nova-member-service 로 옮기면 Feign 이 이 자리를 대신한다.
 * HTTP 와 달리 부른 쪽의 트랜잭션에 참여한다.
 */
@Component
@RequiredArgsConstructor
public class LocalAccountInternalClient implements AccountInternalClient {

    private final MemberAccountService memberAccountService;
    private final InternalAccountService internalAccountService;
    private final Clock clock;

    @Override
    public AccountInternalDto.Account getMyAccount() {
        return account(memberAccountService.getAccount(currentUserId()));
    }

    @Override
    public void changeMyAddress(AccountInternalDto.AddressRequest request) {
        memberAccountService.changeAddress(currentUserId(), request.city(), request.district());
    }

    @Override
    public AccountInternalDto.ProfileSource getProfileSource(Long userId) {
        MemberAccountDto.Created source = memberAccountService.lockForProfile(userId);
        return new AccountInternalDto.ProfileSource(source.userId(), source.userUuid(), source.status(), source.createdAt(), source.lastLoginAt(),
                source.city(), source.cityHash(), source.district(), source.gender(), source.birthDate());
    }

    @Override
    public AccountInternalDto.State getState(Long userId) {
        return state(memberAccountService.lock(userId));
    }

    @Override
    public AccountInternalDto.State getStateByUuid(String userUuid) {
        return memberAccountService.lockByUuid(userUuid).map(LocalAccountInternalClient::state)
                .orElseThrow(UserNotFoundException::new);
    }

    @Override
    public AccountInternalDto.Detail getDetail(Long userId) {
        MemberAccountDto.Detail detail = memberAccountService.getDetail(userId);
        return new AccountInternalDto.Detail(account(detail.account()), detail.suspendedReason(), detail.suspendedAt(),
                detail.suspendedUntil(), detail.purgedAt());
    }

    @Override
    public AccountInternalDto.Names getLoginIds(Collection<Long> userIds) {
        return new AccountInternalDto.Names(memberAccountService.getLoginIds(userIds));
    }

    @Override
    public AccountInternalDto.PastAccounts getPastAccounts(Long userId) {
        return new AccountInternalDto.PastAccounts(memberAccountService.getPastAccounts(userId).stream()
                .map(user -> new AccountInternalDto.PastAccount(user.getId(), user.getCreatedAt(), user.getWithdrawnAt()))
                .toList());
    }

    @Override
    public AccountInternalDto.StatusHistory getStatusHistory(Long userId) {
        var changes = memberAccountService.getStatusHistory(userId);
        Map<Long, String> actors = memberAccountService.getLoginIds(changes.stream().map(change -> change.getActorUserId()).filter(Objects::nonNull).distinct().toList());
        return new AccountInternalDto.StatusHistory(changes.stream()
                .map(change -> new AccountInternalDto.StatusChange(change.getCreatedAt(), change.getFromStatus(), change.getToStatus(), change.getReason(),
                        change.getActorUserId() == null ? null : actors.get(change.getActorUserId())))
                .toList());
    }

    public AccountInternalDto.Names getName(Long userId) {
        return new AccountInternalDto.Names(memberAccountService.getNames(List.of(userId)));
    }

    @Override
    public AccountInternalDto.AccessDays getAccessDays(Long userId, int page, int size) {
        var days = memberAccountService.getAccessDays(userId, page, size);
        return new AccountInternalDto.AccessDays(days.getContent().stream()
                .map(row -> new AccountInternalDto.AccessDay(LocalDate.parse(row[0].toString()), ((Number) row[1]).longValue(), (LocalDateTime) row[2]))
                .toList(), days.getTotalElements());
    }

    @Override
    public AccountInternalDto.AccessLogs getAccessLogs(Long userId, LocalDate date) {
        return new AccountInternalDto.AccessLogs(memberAccountService.getAccessLogs(userId, date).stream()
                .map(log -> new AccountInternalDto.AccessLog(log.getLoggedAt(), log.getDeviceId(), log.getDeviceType(), log.getAppVersion(), log.getIpAddress()))
                .toList());
    }

    @Override
    public AccountInternalDto.Names getMaskedNames(Collection<Long> userIds) {
        return new AccountInternalDto.Names(memberAccountService.getMaskedNames(userIds));
    }

    @Override
    public AccountInternalDto.UserIds findByName(AccountInternalDto.NameRequest request) {
        return new AccountInternalDto.UserIds(memberAccountService.findIdsByName(request.name()));
    }

    @Override
    public AccountInternalDto.UserIds findByContact(AccountInternalDto.ContactRequest request) {
        return new AccountInternalDto.UserIds(memberAccountService.findMemberIdsByContact(request.contact()));
    }

    @Override
    public void suspend(Long userId, AccountInternalDto.SuspendRequest request) {
        internalAccountService.suspend(userId, request.reason(), request.startedAt(), request.until());
    }

    @Override
    public void resume(Long userId) {
        internalAccountService.resume(userId);
    }

    @Override
    public void approve(Long userId) {
        internalAccountService.approve(userId);
    }

    @Override
    public void blockSignup(Long userId) {
        internalAccountService.changeSignupBlock(userId, true);
    }

    @Override
    public AccountInternalDto.Reviewers getReviewers() {
        return internalAccountService.getReviewers();
    }

    @Override
    public void sendReviewMail(Long userId, AccountInternalDto.ReviewMailRequest request) {
        internalAccountService.sendReviewMail(userId, request.approved(), request.reason());
    }

    @Override
    public void unblockSignup(Long userId) {
        internalAccountService.changeSignupBlock(userId, false);
    }

    @Override
    public void increaseReportCount(Long userId) {
        internalAccountService.increaseReportCount(userId);
    }

    @Override
    public AccountInternalDto.UserIds findPurgeTargets(AccountInternalDto.PurgeTargetRequest request) {
        return new AccountInternalDto.UserIds(memberAccountService.findPurgeTargets(request.afterId(), request.withdrawnBefore(),
                request.heldUserIds(), request.size()));
    }

    @Override
    public void purge(Long userId, AccountInternalDto.PurgeRequest request) {
        internalAccountService.purge(userId, request.withdrawnBefore(), request.releaseIdentity(), LocalDateTime.now(clock));
    }

    private static Long currentUserId() {
        if (UserContext.getUserInfo() == null || UserContext.getUserInfo().userId() == null) {
            throw new UnauthorizedException(CommonErrorCode.AUTH_UNAUTHORIZED);
        }
        return UserContext.getUserInfo().userId();
    }

    private static AccountInternalDto.State state(MemberAccountDto.State state) {
        return new AccountInternalDto.State(state.userId(), state.userUuid(), state.role(), state.status(), state.suspendedAt(),
                state.suspendedUntil(), state.withdrawnAt(), state.purgedAt());
    }

    private static AccountInternalDto.Account account(AccountDto.AccountResponse account) {
        AccountDto.AgreementsResponse agreements = account.agreements();
        return new AccountInternalDto.Account(account.userUuid(), account.email(), account.name(), account.phoneNumber(),
                account.city(), account.district(), account.loginProvider(), agreements.isTermsAgreed(), agreements.isPrivacyAgreed(),
                agreements.isLocationAgreed(), agreements.isMarketingAgreed());
    }
}
