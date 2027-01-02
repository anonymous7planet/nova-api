package com.nova.anonymousplanet.member.service;

import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionSynchronization;
import java.util.stream.Collectors;
import java.util.function.Function;
import java.util.Map;
import java.util.EnumMap;
import java.time.LocalDate;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.data.domain.Sort;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Page;
import com.nova.anonymousplanet.security.permission.AdminPermissions;
import com.nova.anonymousplanet.core.exception.category.BadRequestException;
import com.nova.anonymousplanet.member.repository.MemberApplicationRepository;
import com.nova.anonymousplanet.member.entity.MemberApplicationEntity;
import com.nova.anonymousplanet.member.constant.RejectTypeCode;
import com.nova.anonymousplanet.member.constant.ApplicationStatusCode;
import com.nova.anonymousplanet.member.constant.ApplicationStageCode;
import com.nova.anonymousplanet.member.constant.AppealStatusCode;
import com.nova.anonymousplanet.client.account.AccountInternalDto;
import com.nova.anonymousplanet.client.account.AccountInternalClient;
import com.nova.anonymousplanet.member.constant.NotificationTypeCode;
import com.nova.anonymousplanet.member.exception.MemberErrorCode;
import com.nova.anonymousplanet.member.exception.user.UserNotFoundException;
import com.nova.anonymousplanet.member.constant.SignupApprovalCode;
import com.nova.anonymousplanet.member.dto.v1.SignupApprovalDto;
import com.nova.anonymousplanet.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.member.repository.UserProfileRepository;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.core.exception.category.ConflictException;
import com.nova.anonymousplanet.security.activity.AdminActivityContext;
import com.nova.anonymousplanet.security.context.UserInfo;
import java.time.Clock;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.service
 * fileName : SignupApprovalService
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 가입 승인제. 켜 두면 새 회원은 관리자가 승인할 때까지 소개·친구·신고를 쓸 수 없다 (SignupApprovalInterceptor)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
@Slf4j
@Service
public class SignupApprovalService extends ApplicationReviewService {

    private final AccountInternalClient accountClient;
    private final ServiceModeService serviceModeService;

    public SignupApprovalService(AccountInternalClient accountClient, UserProfileRepository userProfileRepository,
                                 ServiceModeService serviceModeService, NotificationService notificationService, Clock clock,
                                 MemberApplicationRepository applicationRepository, ApplicationItems items, ReviewerAssigner assigner) {
        super(userProfileRepository, applicationRepository, notificationService, clock, items, assigner, accountClient);
        this.accountClient = accountClient;
        this.serviceModeService = serviceModeService;
    }

    /** 프로필을 저장하면 가입 신청이 만들어진다 */
    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    public void open(NewProfileAccountSync.ProfileCreated event) {
        UserProfileEntity profile = findProfile(event.userId());
        if (profile.getApproval() == SignupApprovalCode.WAITING) {
            apply(profile.getId(), null);
        }
    }

    @Transactional(readOnly = true)
    public SignupApprovalDto.MyApproval getMyApproval(Long userId) {
        return toMine(findProfile(userId));
    }

    /** 반려된 회원이 다시 신청한다. 반려 상태가 아니면 아무것도 바꾸지 않는다 */
    @Transactional
    public SignupApprovalDto.MyApproval reapply(Long userId) {
        // 프로필 행을 잠가, 동시에 누른 승인·반려가 끝나기를 기다린다
        UserProfileEntity profile = userProfileRepository.findForUpdate(userId).orElseThrow(UserNotFoundException::new);
        if (profile.getApproval() == SignupApprovalCode.REJECTED) {
            apply(userId, latest(userId));
            profile.clearRejection();
            log.info("가입 다시 신청 userUuid={}", profile.getUserUuid());
        }
        return toMine(profile);
    }

    /** 영구 반려에 이의를 낸다 */
    @Transactional
    public SignupApprovalDto.MyApproval appeal(Long userId, String content) {
        UserProfileEntity profile = userProfileRepository.findForUpdate(userId).orElseThrow(UserNotFoundException::new);
        MemberApplicationEntity application = latest(userId);
        if (application == null) {
            throw new ConflictException(MemberErrorCode.APPEAL_NOT_ALLOWED);
        }
        application.appeal(content.trim(), now());
        return toMine(profile);
    }

    @Override
    protected ApplicationStageCode stage() {
        return ApplicationStageCode.SIGNUP;
    }

    /** 없거나 탈퇴한 회원, 관리자 계정은 404. 승인 대기가 아니면 409 */
    @Override
    protected void requireReviewable(UserProfileEntity profile) {
        AccountInternalDto.State account = accountClient.getState(profile.getId());
        if (account.role() != UserRoleCode.USER || account.status() == UserStatusCode.WITHDRAWN) {
            throw new UserNotFoundException();
        }
        if (account.status() != UserStatusCode.PENDING) {
            throw new ConflictException(MemberErrorCode.SIGNUP_NOT_WAITING);
        }
    }

    @Override
    protected boolean isUnderReview(UserProfileEntity profile) {
        return profile.getApproval() != SignupApprovalCode.APPROVED;
    }

    /** 신청 표가 생기기 전의 대기 회원은 여기서 신청을 만든다 */
    @Override
    protected MemberApplicationEntity current(UserProfileEntity profile) {
        MemberApplicationEntity application = latest(profile.getId());
        return application == null ? apply(profile.getId(), null) : application;
    }

    @Override
    protected void onApprove(UserProfileEntity profile) {
        profile.approve(serviceModeService.resolve(profile.getBirthDate(), profile.getSelectedMode()));
        notificationService.notify(profile.getId(), NotificationTypeCode.SIGNUP_APPROVED, null, null, null);
        mailAfterCommit(profile.getId(), true, null);
        accountClient.approve(profile.getId()); // 계정 변경(승인·로그아웃)은 마지막에
    }

    @Override
    protected void onReject(UserProfileEntity profile, String reason) {
        profile.reject(reason, now());
        notificationService.notify(profile.getId(), NotificationTypeCode.SIGNUP_REJECTED, null, null, null);
        mailAfterCommit(profile.getId(), false, reason);
    }

    @Override
    protected void onPermanentReject(UserProfileEntity profile) {
        accountClient.blockSignup(profile.getId());
    }

    @Override
    protected void onAppealAccepted(UserProfileEntity profile) {
        accountClient.unblockSignup(profile.getId());
        onApprove(profile);
    }

    @Override
    protected void onAppealDeclined(UserProfileEntity profile) {
        notificationService.notify(profile.getId(), NotificationTypeCode.SIGNUP_REJECTED, null, null, null);
        mailAfterCommit(profile.getId(), false, latest(profile.getId()).getReason());
    }

    /** 결과를 저장한 뒤에 auth 에 메일을 부탁한다. 메일이 안 가도 심사 결과는 남고, 앱 알림은 이미 갔다 */
    private void mailAfterCommit(Long userId, boolean approved, String reason) {
        Runnable send = () -> {
            try {
                accountClient.sendReviewMail(userId, new AccountInternalDto.ReviewMailRequest(approved, reason));
            } catch (RuntimeException e) {
                log.warn("가입 심사 결과 메일 요청 실패 userId={}", userId, e);
            }
        };
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            send.run();
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                send.run();
            }
        });
    }

    private SignupApprovalDto.MyApproval toMine(UserProfileEntity profile) {
        return SignupApprovalDto.MyApproval.from(profile, latest(profile.getId()));
    }

    private UserProfileEntity findProfile(Long userId) {
        return userProfileRepository.findById(userId).orElseThrow(UserNotFoundException::new);
    }
}
