package com.nova.anonymousplanet.member.support;

import com.nova.anonymousplanet.client.account.AccountInternalClient;
import com.nova.anonymousplanet.client.account.AccountInternalDto;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.member.exception.user.UserNotFoundException;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 메모리에 계정을 두는 테스트용 내부 계정 API. 상태 변경만 auth 처럼 동작한다(auth 쪽 규칙은 auth 테스트가 확인한다).
 * 조회(상세·이름·아이디·검색)는 테스트가 값을 직접 넣는다.
 */
public class FakeAccountClient implements AccountInternalClient {

    /** 심사를 맡을 수 있는 계정. 비면 담당자를 정하지 않아 최고관리자만 처리한다 */
    public final java.util.List<AccountInternalDto.Reviewer> reviewers = new java.util.concurrent.CopyOnWriteArrayList<>(java.util.List.of(new AccountInternalDto.Reviewer(9L, "operator", "심사자", com.nova.anonymousplanet.core.constant.UserRoleCode.MANAGER)));

    /** 부탁받은 심사 결과 메일 ({@code userId:승인:사유}) */
    public final java.util.List<String> reviewMails = new java.util.concurrent.CopyOnWriteArrayList<>();

    private final Map<Long, FakeAccount> accounts = new LinkedHashMap<>();
    private final Clock clock;
    public final List<String> loggedOut = new ArrayList<>();
    public final Map<Long, String> loginIds = new LinkedHashMap<>();
    public final Map<Long, String> maskedNames = new LinkedHashMap<>();
    public final Map<Long, AccountInternalDto.Detail> details = new LinkedHashMap<>();
    public final Map<String, List<Long>> contacts = new LinkedHashMap<>();

    public FakeAccountClient(Clock clock) {
        this.clock = clock;
    }

    public FakeAccount add(FakeAccount account) {
        accounts.put(account.getId(), account);
        return account;
    }

    private FakeAccount find(Long userId) {
        FakeAccount account = accounts.get(userId);
        if (account == null) {
            throw new UserNotFoundException();
        }
        return account;
    }

    private static AccountInternalDto.State state(FakeAccount a) {
        return new AccountInternalDto.State(a.getId(), a.getUuid(), a.getRole(), a.getStatus(), a.getSuspendedAt(),
                a.getSuspendedUntil(), a.getWithdrawnAt(), a.getPurgedAt());
    }

    @Override
    public AccountInternalDto.State getState(Long userId) {
        return state(find(userId));
    }

    @Override
    public AccountInternalDto.State getStateByUuid(String userUuid) {
        return accounts.values().stream().filter(a -> a.getUuid().equals(userUuid)).findFirst()
                .map(FakeAccountClient::state).orElseThrow(UserNotFoundException::new);
    }

    @Override
    public void suspend(Long userId, AccountInternalDto.SuspendRequest request) {
        FakeAccount account = find(userId);
        account.suspendUntil(request.reason(), request.startedAt(), request.until());
        loggedOut.add(account.getUuid());
    }

    @Override
    public void resume(Long userId) {
        FakeAccount account = find(userId);
        account.resume();
        loggedOut.add(account.getUuid());
    }

    @Override
    public void approve(Long userId) {
        FakeAccount account = find(userId);
        account.approveRegistration();
        loggedOut.add(account.getUuid());
    }

    public final java.util.Set<Long> signupBlocked = new java.util.HashSet<>();

    @Override
    public AccountInternalDto.Reviewers getReviewers() {
        return new AccountInternalDto.Reviewers(java.util.List.copyOf(reviewers));
    }

    @Override
    public void sendReviewMail(Long userId, AccountInternalDto.ReviewMailRequest request) {
        reviewMails.add(userId + ":" + request.approved() + ":" + request.reason());
    }

    @Override
    public void blockSignup(Long userId) {
        find(userId);
        signupBlocked.add(userId);
    }

    @Override
    public void unblockSignup(Long userId) {
        signupBlocked.remove(userId);
    }

    @Override
    public void increaseReportCount(Long userId) {
        find(userId);
    }

    @Override
    public AccountInternalDto.UserIds findPurgeTargets(AccountInternalDto.PurgeTargetRequest request) {
        return new AccountInternalDto.UserIds(accounts.values().stream()
                .filter(a -> a.getId() > request.afterId() && a.getRole() == UserRoleCode.USER && a.getStatus() == UserStatusCode.WITHDRAWN)
                .filter(a -> a.getWithdrawnAt().isBefore(request.withdrawnBefore()))
                .map(FakeAccount::getId).limit(request.size()).toList());
    }

    @Override
    public void purge(Long userId, AccountInternalDto.PurgeRequest request) {
        FakeAccount account = find(userId);
        if (account.getPurgedAt() == null) {
            account.purge(LocalDateTime.now(clock));
        }
        if (request.releaseIdentity()) {
            account.releaseIdentity();
        }
    }

    @Override
    public AccountInternalDto.Detail getDetail(Long userId) {
        return details.get(userId);
    }

    @Override
    public AccountInternalDto.Names getLoginIds(Collection<Long> userIds) {
        return names(loginIds, userIds);
    }

    public final java.util.Map<Long, String> fullNames = new java.util.HashMap<>();

    @Override
    public AccountInternalDto.Names getName(Long userId) {
        return names(fullNames, java.util.List.of(userId));
    }

    /** 테스트에서 채운다 */
    public final java.util.Map<Long, java.util.List<AccountInternalDto.PastAccount>> pastAccounts = new java.util.HashMap<>();

    @Override
    public AccountInternalDto.PastAccounts getPastAccounts(Long userId) {
        return new AccountInternalDto.PastAccounts(pastAccounts.getOrDefault(userId, java.util.List.of()));
    }

    @Override
    public AccountInternalDto.StatusHistory getStatusHistory(Long userId) {
        return new AccountInternalDto.StatusHistory(java.util.List.of(new AccountInternalDto.StatusChange(
                java.time.LocalDateTime.of(2027, 1, 1, 10, 0), null, com.nova.anonymousplanet.core.constant.UserStatusCode.PENDING, null, null)));
    }

    @Override
    public AccountInternalDto.AccessDays getAccessDays(Long userId, int page, int size) {
        return new AccountInternalDto.AccessDays(java.util.List.of(new AccountInternalDto.AccessDay(
                java.time.LocalDate.of(2027, 1, 1), 1, java.time.LocalDateTime.of(2027, 1, 1, 10, 0))), 1);
    }

    @Override
    public AccountInternalDto.AccessLogs getAccessLogs(Long userId, java.time.LocalDate date) {
        return new AccountInternalDto.AccessLogs(java.util.List.of(new AccountInternalDto.AccessLog(
                date.atTime(10, 0), "phone", "ANDROID", "1.0.0", "10.0.0.1")));
    }

    @Override
    public AccountInternalDto.Names getMaskedNames(Collection<Long> userIds) {
        return names(maskedNames, userIds);
    }

    private static AccountInternalDto.Names names(Map<Long, String> source, Collection<Long> userIds) {
        Map<Long, String> found = new LinkedHashMap<>();
        userIds.stream().filter(source::containsKey).forEach(id -> found.put(id, source.get(id)));
        return new AccountInternalDto.Names(found);
    }

    @Override
    public AccountInternalDto.UserIds findByName(AccountInternalDto.NameRequest request) {
        return new AccountInternalDto.UserIds(List.of());
    }

    @Override
    public AccountInternalDto.UserIds findByContact(AccountInternalDto.ContactRequest request) {
        return new AccountInternalDto.UserIds(contacts.getOrDefault(request.contact(), List.of()));
    }

    @Override
    public AccountInternalDto.Account getMyAccount() {
        throw new UnsupportedOperationException();
    }

    @Override
    public void changeMyAddress(AccountInternalDto.AddressRequest request) {
        throw new UnsupportedOperationException();
    }

    @Override
    public AccountInternalDto.ProfileSource getProfileSource(Long userId) {
        throw new UnsupportedOperationException();
    }
}
