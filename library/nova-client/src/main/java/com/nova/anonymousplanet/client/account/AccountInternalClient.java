package com.nova.anonymousplanet.client.account;

import org.springframework.format.annotation.DateTimeFormat;
import java.time.LocalDate;
import java.util.Collection;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.client.account
 * fileName : AccountInternalClient
 * author : Jinhong Min
 * date : 2026-12-28
 * description : 다른 서비스가 auth 의 계정을 다루는 통로 (서비스끼리만 쓰는 API)
 * - auth 가 응답하지 않으면 예외가 난다. 잡아서 넘기지 않는다. 화면에는 정지인데 실제로는 로그인되는 일을 막기 위해서다.
 * - 상태를 바꾸는 호출은 자기 DB 저장을 모두 끝낸 뒤 트랜잭션의 마지막에 부른다. 앞에서 부르면 뒤에서 실패했을 때 계정만 바뀐다.
 * - 응답만 늦어 실패로 보일 수 있다. 상태를 바꾸는 API 는 같은 요청을 다시 보내도 괜찮다 (신고 횟수만 빼고).
 * - 쓰려면 @EnableFeignClients 의 basePackages 에 이 패키지를 넣는다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-28      Jinhong Min      최초 생성
 * ==============================================
 */
@FeignClient(name = "nova-auth-service", contextId = "accountInternalClient", path = AccountInternalClient.PATH)
public interface AccountInternalClient {

    String PATH = "/internal/v1/accounts";

    /** 로그인한 회원 본인의 계정 정보 (원래 값) */
    @GetMapping("/me")
    AccountInternalDto.Account getMyAccount();

    /** 로그인한 회원 본인의 사는 곳을 바꾼다 */
    @PutMapping("/me/address")
    void changeMyAddress(@RequestBody AccountInternalDto.AddressRequest request);

    /** 관리자 계정이면 404 */
    @GetMapping("/{userId}/profile-source")
    AccountInternalDto.ProfileSource getProfileSource(@PathVariable("userId") Long userId);

    @GetMapping("/{userId}/state")
    AccountInternalDto.State getState(@PathVariable("userId") Long userId);

    /** 관리자 회원 상세 (이름·이메일·휴대폰은 가린 값) */
    /** uuid 로 지금 상태를 읽는다. 없는 회원은 404 */
    @GetMapping("/by-uuid/{userUuid}/state")
    AccountInternalDto.State getStateByUuid(@PathVariable("userUuid") String userUuid);

    @GetMapping("/{userId}/detail")
    AccountInternalDto.Detail getDetail(@PathVariable("userId") Long userId);

    @GetMapping("/login-ids")
    AccountInternalDto.Names getLoginIds(@RequestParam("userIds") Collection<Long> userIds);

    @GetMapping("/{userId}/status-history")
    AccountInternalDto.StatusHistory getStatusHistory(@PathVariable("userId") Long userId);
    @GetMapping("/{userId}/past-accounts")
    AccountInternalDto.PastAccounts getPastAccounts(@PathVariable("userId") Long userId);

    /** 가리지 않은 이름. 이유를 남기는 "이름 보기"에만 쓴다. 개인정보를 지운 회원은 들어 있지 않다 */
    @GetMapping("/{userId}/name")
    AccountInternalDto.Names getName(@PathVariable("userId") Long userId);

    @GetMapping("/{userId}/access-days")
    AccountInternalDto.AccessDays getAccessDays(@PathVariable("userId") Long userId, @RequestParam("page") int page, @RequestParam("size") int size);

    @GetMapping("/{userId}/access-logs")
    AccountInternalDto.AccessLogs getAccessLogs(@PathVariable("userId") Long userId,
                                                @RequestParam("date") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date);

    @GetMapping("/masked-names")
    AccountInternalDto.Names getMaskedNames(@RequestParam("userIds") Collection<Long> userIds);

    /** 이메일 또는 휴대폰 번호가 정확히 같은 회원 */
    @PostMapping("/search")
    AccountInternalDto.UserIds findByContact(@RequestBody AccountInternalDto.ContactRequest request);

    /** 이름(전체)이 정확히 같은 회원 */
    @PostMapping("/search-name")
    AccountInternalDto.UserIds findByName(@RequestBody AccountInternalDto.NameRequest request);

    /** 정지하고 모든 기기에서 바로 로그아웃한다. 둘 중 하나라도 실패하면 정지도 취소된다 */
    @PostMapping("/{userId}/suspend")
    void suspend(@PathVariable("userId") Long userId, @RequestBody AccountInternalDto.SuspendRequest request);

    @PostMapping("/{userId}/resume")
    void resume(@PathVariable("userId") Long userId);

    /** 가입을 승인하고, 옛 상태가 담긴 로그인을 끊는다 */
    @PostMapping("/{userId}/approve")
    void approve(@PathVariable("userId") Long userId);

    /** 가입 영구 반려: 탈퇴한 뒤에도 같은 정보로 다시 가입할 수 없게 한다 */
    @PostMapping("/{userId}/signup-block")
    void blockSignup(@PathVariable("userId") Long userId);

    /** 심사를 맡을 수 있는 사용 중인 계정 (매니저 이상, 최고관리자 포함) */
    @GetMapping("/reviewers")
    AccountInternalDto.Reviewers getReviewers();

    /** 가입 심사 결과를 회원 이메일로 알린다 (주소는 auth 만 안다) */
    @PostMapping("/{userId}/review-mail")
    void sendReviewMail(@PathVariable("userId") Long userId, @RequestBody AccountInternalDto.ReviewMailRequest request);

    /** 영구 반려 이의를 받아들여 차단을 푼다 */
    @DeleteMapping("/{userId}/signup-block")
    void unblockSignup(@PathVariable("userId") Long userId);

    /** 신고 횟수를 1 올린다. 두 번 부르면 두 번 오른다 */
    @PostMapping("/{userId}/report-count")
    void increaseReportCount(@PathVariable("userId") Long userId);

    @PostMapping("/purge-targets")
    AccountInternalDto.UserIds findPurgeTargets(@RequestBody AccountInternalDto.PurgeTargetRequest request);

    /** 탈퇴한 회원의 개인정보를 지운다. 되돌릴 수 없다 */
    @PostMapping("/{userId}/purge")
    void purge(@PathVariable("userId") Long userId, @RequestBody AccountInternalDto.PurgeRequest request);
}
