package com.nova.anonymousplanet.auth.controller.internal;

import com.nova.anonymousplanet.auth.dto.v1.AccountDto;
import com.nova.anonymousplanet.auth.dto.v1.MemberAccountDto;
import com.nova.anonymousplanet.auth.service.InternalAccountService;
import com.nova.anonymousplanet.auth.service.MemberAccountService;
import com.nova.anonymousplanet.client.account.AccountInternalClient;
import com.nova.anonymousplanet.client.account.AccountInternalDto;
import com.nova.anonymousplanet.core.constant.error.CommonErrorCode;
import com.nova.anonymousplanet.core.exception.category.UnauthorizedException;
import com.nova.anonymousplanet.security.annotation.CurrentUserId;
import io.swagger.v3.oas.annotations.Hidden;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.controller.internal
 * fileName : InternalAccountController
 * author : Jinhong Min
 * date : 2026-12-28
 * description : 다른 서비스가 회원 계정을 다루는 내부 API. 주소와 값은 nova-client 의 AccountInternalClient 와 짝이다.
 * 앱·관리자 화면은 부를 수 없다: 게이트웨이가 404 로 막고(ServiceManagementBlockFilter), 여기서도 403 으로 막는다(InternalApiInterceptor)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-28      Jinhong Min      최초 생성
 * ==============================================
 */
@Hidden
@RestController
@RequestMapping(AccountInternalClient.PATH)
@RequiredArgsConstructor
public class InternalAccountController {

    private final MemberAccountService memberAccountService;
    private final InternalAccountService internalAccountService;
    private final Clock clock;

    @GetMapping("/me")
    public AccountInternalDto.Account getMyAccount(@CurrentUserId Long userId) {
        return account(memberAccountService.getAccount(requireLogin(userId)));
    }

    @PutMapping("/me/address")
    public void changeMyAddress(@CurrentUserId Long userId, @RequestBody AccountInternalDto.AddressRequest request) {
        memberAccountService.changeAddress(requireLogin(userId), request.city(), request.district());
    }

    @GetMapping("/{userId}/profile-source")
    public AccountInternalDto.ProfileSource getProfileSource(@PathVariable Long userId) {
        MemberAccountDto.Created source = memberAccountService.lockForProfile(userId);
        return new AccountInternalDto.ProfileSource(source.userId(), source.userUuid(), source.status(), source.createdAt(), source.lastLoginAt(),
                source.city(), source.cityHash(), source.district(), source.gender(), source.birthDate());
    }

    @GetMapping("/{userId}/state")
    public AccountInternalDto.State getState(@PathVariable Long userId) {
        MemberAccountDto.State state = memberAccountService.lock(userId);
        return new AccountInternalDto.State(state.userId(), state.userUuid(), state.role(), state.status(), state.suspendedAt(),
                state.suspendedUntil(), state.withdrawnAt(), state.purgedAt());
    }

    @GetMapping("/{userId}/detail")
    public AccountInternalDto.Detail getDetail(@PathVariable Long userId) {
        MemberAccountDto.Detail detail = memberAccountService.getDetail(userId);
        return new AccountInternalDto.Detail(account(detail.account()), detail.suspendedReason(), detail.suspendedAt(),
                detail.suspendedUntil(), detail.purgedAt());
    }

    @GetMapping("/login-ids")
    public AccountInternalDto.Names getLoginIds(@RequestParam List<Long> userIds) {
        return new AccountInternalDto.Names(memberAccountService.getLoginIds(userIds));
    }

    @GetMapping("/masked-names")
    public AccountInternalDto.Names getMaskedNames(@RequestParam List<Long> userIds) {
        return new AccountInternalDto.Names(memberAccountService.getMaskedNames(userIds));
    }

    @PostMapping("/search")
    public AccountInternalDto.UserIds findByContact(@RequestBody AccountInternalDto.ContactRequest request) {
        return new AccountInternalDto.UserIds(memberAccountService.findMemberIdsByContact(request.contact()));
    }

    @PostMapping("/{userId}/suspend")
    public void suspend(@PathVariable Long userId, @RequestBody AccountInternalDto.SuspendRequest request) {
        internalAccountService.suspend(userId, request.reason(), request.startedAt(), request.until());
    }

    @PostMapping("/{userId}/resume")
    public void resume(@PathVariable Long userId) {
        internalAccountService.resume(userId);
    }

    @PostMapping("/{userId}/approve")
    public void approve(@PathVariable Long userId) {
        internalAccountService.approve(userId);
    }

    @PostMapping("/{userId}/report-count")
    public void increaseReportCount(@PathVariable Long userId) {
        internalAccountService.increaseReportCount(userId);
    }

    @PostMapping("/purge-targets")
    public AccountInternalDto.UserIds findPurgeTargets(@RequestBody AccountInternalDto.PurgeTargetRequest request) {
        return new AccountInternalDto.UserIds(memberAccountService.findPurgeTargets(request.afterId(), request.withdrawnBefore(),
                request.heldUserIds(), request.size()));
    }

    @PostMapping("/{userId}/purge")
    public void purge(@PathVariable Long userId, @RequestBody AccountInternalDto.PurgeRequest request) {
        internalAccountService.purge(userId, request.withdrawnBefore(), request.releaseIdentity(), LocalDateTime.now(clock));
    }

    private static Long requireLogin(Long userId) {
        if (userId == null) {
            throw new UnauthorizedException(CommonErrorCode.AUTH_UNAUTHORIZED);
        }
        return userId;
    }

    private static AccountInternalDto.Account account(AccountDto.AccountResponse account) {
        AccountDto.AgreementsResponse agreements = account.agreements();
        return new AccountInternalDto.Account(account.userUuid(), account.email(), account.name(), account.phoneNumber(),
                account.city(), account.district(), account.loginProvider(), agreements.isTermsAgreed(), agreements.isPrivacyAgreed(),
                agreements.isLocationAgreed(), agreements.isMarketingAgreed());
    }
}
