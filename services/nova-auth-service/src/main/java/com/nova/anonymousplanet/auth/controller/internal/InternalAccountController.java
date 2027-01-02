package com.nova.anonymousplanet.auth.controller.internal;

import org.springframework.format.annotation.DateTimeFormat;
import java.time.LocalDate;
import com.nova.anonymousplanet.auth.service.LocalAccountInternalClient;
import com.nova.anonymousplanet.client.account.AccountInternalClient;
import com.nova.anonymousplanet.client.account.AccountInternalDto;
import io.swagger.v3.oas.annotations.Hidden;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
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

    private final LocalAccountInternalClient accountClient;

    @GetMapping("/me")
    public AccountInternalDto.Account getMyAccount() {
        return accountClient.getMyAccount();
    }

    @PutMapping("/me/address")
    public void changeMyAddress(@RequestBody AccountInternalDto.AddressRequest request) {
        accountClient.changeMyAddress(request);
    }

    @GetMapping("/{userId}/profile-source")
    public AccountInternalDto.ProfileSource getProfileSource(@PathVariable Long userId) {
        return accountClient.getProfileSource(userId);
    }

    @GetMapping("/{userId}/state")
    public AccountInternalDto.State getState(@PathVariable Long userId) {
        return accountClient.getState(userId);
    }

    @GetMapping("/by-uuid/{userUuid}/state")
    public AccountInternalDto.State getStateByUuid(@PathVariable String userUuid) {
        return accountClient.getStateByUuid(userUuid);
    }

    @GetMapping("/{userId}/detail")
    public AccountInternalDto.Detail getDetail(@PathVariable Long userId) {
        return accountClient.getDetail(userId);
    }

    @PostMapping("/search-name")
    public AccountInternalDto.UserIds findByName(@RequestBody AccountInternalDto.NameRequest request) {
        return accountClient.findByName(request);
    }

    @GetMapping("/reviewers")
    public AccountInternalDto.Reviewers getReviewers() {
        return accountClient.getReviewers();
    }

    @GetMapping("/login-ids")
    public AccountInternalDto.Names getLoginIds(@RequestParam List<Long> userIds) {
        return accountClient.getLoginIds(userIds);
    }

    @GetMapping("/{userId}/status-history")
    public AccountInternalDto.StatusHistory getStatusHistory(@PathVariable Long userId) {
        return accountClient.getStatusHistory(userId);
    }

    @GetMapping("/{userId}/past-accounts")
    public AccountInternalDto.PastAccounts getPastAccounts(@PathVariable Long userId) {
        return accountClient.getPastAccounts(userId);
    }

    @GetMapping("/{userId}/name")
    public AccountInternalDto.Names getName(@PathVariable Long userId) {
        return accountClient.getName(userId);
    }

    @GetMapping("/{userId}/access-days")
    public AccountInternalDto.AccessDays getAccessDays(@PathVariable Long userId, @RequestParam int page, @RequestParam int size) {
        return accountClient.getAccessDays(userId, page, size);
    }

    @GetMapping("/{userId}/access-logs")
    public AccountInternalDto.AccessLogs getAccessLogs(@PathVariable Long userId, @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return accountClient.getAccessLogs(userId, date);
    }

    @GetMapping("/masked-names")
    public AccountInternalDto.Names getMaskedNames(@RequestParam List<Long> userIds) {
        return accountClient.getMaskedNames(userIds);
    }

    @PostMapping("/search")
    public AccountInternalDto.UserIds findByContact(@RequestBody AccountInternalDto.ContactRequest request) {
        return accountClient.findByContact(request);
    }

    @PostMapping("/{userId}/suspend")
    public void suspend(@PathVariable Long userId, @RequestBody AccountInternalDto.SuspendRequest request) {
        accountClient.suspend(userId, request);
    }

    @PostMapping("/{userId}/resume")
    public void resume(@PathVariable Long userId) {
        accountClient.resume(userId);
    }

    @PostMapping("/{userId}/approve")
    public void approve(@PathVariable Long userId) {
        accountClient.approve(userId);
    }

    @PostMapping("/{userId}/signup-block")
    public void blockSignup(@PathVariable Long userId) {
        accountClient.blockSignup(userId);
    }

    @PostMapping("/{userId}/review-mail")
    public void sendReviewMail(@PathVariable Long userId, @RequestBody AccountInternalDto.ReviewMailRequest request) {
        accountClient.sendReviewMail(userId, request);
    }

    @DeleteMapping("/{userId}/signup-block")
    public void unblockSignup(@PathVariable Long userId) {
        accountClient.unblockSignup(userId);
    }

    @PostMapping("/{userId}/report-count")
    public void increaseReportCount(@PathVariable Long userId) {
        accountClient.increaseReportCount(userId);
    }

    @PostMapping("/purge-targets")
    public AccountInternalDto.UserIds findPurgeTargets(@RequestBody AccountInternalDto.PurgeTargetRequest request) {
        return accountClient.findPurgeTargets(request);
    }

    @PostMapping("/{userId}/purge")
    public void purge(@PathVariable Long userId, @RequestBody AccountInternalDto.PurgeRequest request) {
        accountClient.purge(userId, request);
    }
}
