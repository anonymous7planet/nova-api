package com.nova.anonymousplanet.auth.service;

import com.nova.anonymousplanet.persistence.crypto.EncryptionProvider;
import java.util.Set;
import com.nova.anonymousplanet.client.account.AccountInternalDto;
import com.nova.anonymousplanet.auth.repository.UserRepository;
import java.util.Map;
import com.nova.anonymousplanet.messaging.producer.EmailEventProducer;
import com.nova.anonymousplanet.auth.messaging.AuthEmail;
import com.nova.anonymousplanet.auth.dto.v1.MemberAccountDto;
import com.nova.anonymousplanet.auth.exception.user.UserNotFoundException;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.core.exception.category.ConflictException;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.service
 * fileName : InternalAccountService
 * author : Jinhong Min
 * date : 2026-12-28
 * description : 다른 서비스가 부르는 계정 변경. 부르는 쪽이 본 상태는 옛 값일 수 있으므로 계정을 잠근 뒤 다시 확인한다.
 * 회원 계정만 다룬다. 관리자 계정이면 404 라서, 부르는 쪽에 버그가 있어도 관리자를 정지하거나 지울 수 없다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-28      Jinhong Min      최초 생성
 * ==============================================
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class InternalAccountService {

    private final MemberAccountService memberAccountService;
    private final EmailEventProducer emailEventProducer;
    private final UserRepository userRepository;
    private final EncryptionProvider encryptionProvider;

    /** 정지하고 로그아웃한다. 로그아웃에 실패하면 정지도 취소된다. 탈퇴한 회원은 409 (정지로 바꾸면 탈퇴가 풀린다) */
    @Transactional
    public void suspend(Long userId, String reason, LocalDateTime startedAt, LocalDateTime until) {
        MemberAccountDto.State member = lockMember(userId);
        if (member.status() == UserStatusCode.WITHDRAWN) {
            throw new ConflictException();
        }
        memberAccountService.suspend(userId, reason, startedAt, until);
        memberAccountService.logoutAll(member.userUuid());
        log.info("내부 호출로 회원 정지 userUuid={}, until={}", member.userUuid(), until);
    }

    /** 정지를 푼다. 이미 정상이면 그대로 둔다. 탈퇴·승인 대기 회원은 409 */
    @Transactional
    public void resume(Long userId) {
        changeToNormal(userId, UserStatusCode.SUSPENDED, () -> memberAccountService.resume(userId));
    }

    /** 가입을 승인하고 로그아웃한다. 이미 정상이면 그대로 둔다. 탈퇴·정지 회원은 409 */
    @Transactional
    public void approve(Long userId) {
        changeToNormal(userId, UserStatusCode.PENDING, () -> memberAccountService.approveRegistration(userId));
    }

    @Transactional
    public void changeSignupBlock(Long userId, boolean blocked) {
        lockMember(userId);
        memberAccountService.changeSignupBlock(userId, blocked);
    }

    /** 심사를 맡을 수 있는 계정: 사용 중(정지·탈퇴 아님)인 매니저 이상 */
    @Transactional(readOnly = true)
    public AccountInternalDto.Reviewers getReviewers() {
        return new AccountInternalDto.Reviewers(userRepository
                .findAllByRoleInAndStatusNotOrderById(Set.of(UserRoleCode.SYSTEM, UserRoleCode.ADMIN, UserRoleCode.MANAGER), UserStatusCode.WITHDRAWN).stream()
                .filter(user -> user.getStatus() == UserStatusCode.NORMAL)
                .map(user -> new AccountInternalDto.Reviewer(user.getId(), user.getLoginId(),
                        user.getPrivacy() == null ? null : encryptionProvider.decrypt(user.getPrivacy().getName()), user.getRole()))
                .toList());
    }

    /** 가입 심사 결과 메일. 개인정보를 지워 주소가 없으면 보내지 않는다 */
    @Transactional(readOnly = true)
    public void sendReviewMail(Long userId, boolean approved, String reason) {
        String email = memberAccountService.getAccount(userId).email();
        if (email == null) {
            return;
        }
        if (approved) {
            emailEventProducer.send(email, AuthEmail.SIGNUP_APPROVED, Map.of());
        } else {
            emailEventProducer.send(email, AuthEmail.SIGNUP_REJECTED, Map.of("reason", reason == null ? "" : reason));
        }
    }

    @Transactional
    public void increaseReportCount(Long userId) {
        lockMember(userId);
        memberAccountService.increaseReportCount(userId);
    }

    /** 탈퇴한 회원의 개인정보를 지운다. 되돌릴 수 없다. 탈퇴하지 않았거나 withdrawnBefore 보다 늦게 탈퇴했으면 409 */
    @Transactional
    public void purge(Long userId, LocalDateTime withdrawnBefore, boolean releaseIdentity, LocalDateTime now) {
        MemberAccountDto.State member = lockMember(userId);
        if (member.status() != UserStatusCode.WITHDRAWN || member.withdrawnAt() == null || !member.withdrawnAt().isBefore(withdrawnBefore)) {
            throw new ConflictException();
        }
        if (member.purgedAt() == null) {
            memberAccountService.purge(userId, now);
        }
        if (releaseIdentity) {
            memberAccountService.releaseIdentity(userId);
        }
        log.info("내부 호출로 탈퇴 회원 개인정보 삭제 userUuid={}, identityReleased={}", member.userUuid(), releaseIdentity);
    }

    private void changeToNormal(Long userId, UserStatusCode from, Runnable change) {
        MemberAccountDto.State member = lockMember(userId);
        if (member.status() == UserStatusCode.NORMAL) {
            return; // 앞선 요청이 처리됐는데 응답만 늦어 다시 보낸 경우
        }
        if (member.status() != from) {
            throw new ConflictException();
        }
        change.run();
        memberAccountService.logoutAll(member.userUuid());
        log.info("내부 호출로 회원 상태 변경 userUuid={}, {} → NORMAL", member.userUuid(), from);
    }

    private MemberAccountDto.State lockMember(Long userId) {
        MemberAccountDto.State account = memberAccountService.lock(userId);
        if (account.role() != UserRoleCode.USER) {
            throw new UserNotFoundException();
        }
        return account;
    }
}
