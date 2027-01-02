package com.nova.anonymousplanet.member.service;

import com.nova.anonymousplanet.sample.constant.ServiceModeCode;
import com.nova.anonymousplanet.member.constant.ApplicationStatusCode;
import com.nova.anonymousplanet.client.account.AccountInternalClient;
import com.nova.anonymousplanet.client.account.AccountInternalDto;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.core.exception.category.ConflictException;
import com.nova.anonymousplanet.member.constant.ApplicationStageCode;
import com.nova.anonymousplanet.member.constant.NotificationTypeCode;
import com.nova.anonymousplanet.member.constant.SignupApprovalCode;
import com.nova.anonymousplanet.member.dto.v1.DatingApplicationDto;
import com.nova.anonymousplanet.member.entity.MemberApplicationEntity;
import com.nova.anonymousplanet.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.member.exception.MemberErrorCode;
import com.nova.anonymousplanet.member.exception.user.UserNotFoundException;
import com.nova.anonymousplanet.member.repository.MemberApplicationRepository;
import com.nova.anonymousplanet.member.repository.UserProfileRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

/** 소개팅 신청과 심사 (F-05). 승인되면 소개팅 모드가 켜진다. 맞선 심사는 여기서 하지 않는다 */
@Slf4j
@Service
public class DatingApplicationService extends ApplicationReviewService {

    private final AccountInternalClient accountClient;
    private final ServiceModeService serviceModeService;
    private final DatingItemService datingItemService;

    private final PreferenceService preferenceService;

    public DatingApplicationService(AccountInternalClient accountClient, UserProfileRepository userProfileRepository,
                                    ServiceModeService serviceModeService, DatingItemService datingItemService,
                                    NotificationService notificationService, Clock clock,
                                    MemberApplicationRepository applicationRepository, ApplicationItems items, ReviewerAssigner assigner,
                                    PreferenceService preferenceService) {
        super(userProfileRepository, applicationRepository, notificationService, clock, items, assigner, accountClient);
        this.accountClient = accountClient;
        this.serviceModeService = serviceModeService;
        this.datingItemService = datingItemService;
        this.preferenceService = preferenceService;
    }

    @Transactional(readOnly = true)
    public DatingApplicationDto.MyApplication getMine(Long userId) {
        return toMine(userProfileRepository.findById(userId).orElseThrow(UserNotFoundException::new));
    }

    /** 가입이 승인된 회원이, 지금 쓸 서비스가 소개팅일 때 필수 항목과 이상형을 다 채우고 신청한다 */
    @Transactional
    public DatingApplicationDto.MyApplication request(Long userId) {
        UserProfileEntity profile = lock(userId);
        if (profile.getApproval() != SignupApprovalCode.APPROVED || profile.canUseDating(now())
                || resolve(profile) != ServiceModeCode.DATE) {
            throw new ConflictException(MemberErrorCode.DATING_APPLICATION_NOT_ALLOWED);
        }
        if (applicationRepository.findFirstByUserIdAndStageOrderByIdDesc(userId, ApplicationStageCode.MATCH)
                .filter(MemberApplicationEntity::isOpen).isPresent()) {
            throw new ConflictException(MemberErrorCode.APPLICATION_UNDER_REVIEW);
        }
        MemberModeService.requireDatable(profile.getGender());
        datingItemService.requireComplete(profile, ServiceModeCode.DATE);
        preferenceService.requireAll(userId, ServiceModeCode.DATE);
        apply(userId, latest(userId));
        log.info("소개팅 신청 userUuid={}", profile.getUserUuid());
        return toMine(profile);
    }

    @Transactional
    public DatingApplicationDto.MyApplication cancel(Long userId) {
        UserProfileEntity profile = lock(userId);
        applied(userId).cancel();
        return toMine(profile);
    }

    @Transactional
    public DatingApplicationDto.MyApplication appeal(Long userId, String content) {
        UserProfileEntity profile = lock(userId);
        applied(userId).appeal(content.trim(), now());
        return toMine(profile);
    }

    @Override
    protected ApplicationStageCode stage() {
        return ApplicationStageCode.DATING;
    }

    /** 탈퇴·정지 회원과 관리자 계정은 심사하지 않는다 */
    @Override
    protected void requireReviewable(UserProfileEntity profile) {
        AccountInternalDto.State account = accountClient.getState(profile.getId());
        if (account.role() != UserRoleCode.USER || account.status() == UserStatusCode.WITHDRAWN) {
            throw new UserNotFoundException();
        }
        if (account.status() != UserStatusCode.NORMAL) {
            throw new ConflictException(MemberErrorCode.APPLICATION_CLOSED);
        }
    }

    @Override
    protected boolean isUnderReview(UserProfileEntity profile) {
        return latest(profile.getId()) != null;
    }

    @Override
    protected MemberApplicationEntity current(UserProfileEntity profile) {
        MemberApplicationEntity application = latest(profile.getId());
        if (application == null || application.getStatus() == ApplicationStatusCode.CANCELLED
                || application.getStatus() == ApplicationStatusCode.APPROVED && application.getAppealStatus() == null) {
            throw new ConflictException(MemberErrorCode.APPLICATION_CLOSED);
        }
        return application;
    }

    /** 심사를 기다리는 동안 사진 등을 지웠을 수 있어 다시 확인한다 */
    @Override
    protected void onApprove(UserProfileEntity profile) {
        datingItemService.requireComplete(profile, ServiceModeCode.DATE);
        profile.approveDating(now());
        notificationService.notify(profile.getId(), NotificationTypeCode.DATING_APPROVED, null, null, null);
    }

    @Override
    protected void onReject(UserProfileEntity profile, String reason) {
        notificationService.notify(profile.getId(), NotificationTypeCode.DATING_REJECTED, null, null, null);
    }

    @Override
    protected void onAppealDeclined(UserProfileEntity profile) {
        notificationService.notify(profile.getId(), NotificationTypeCode.DATING_REJECTED, null, null, null);
    }

    private UserProfileEntity lock(Long userId) {
        return userProfileRepository.findForUpdate(userId).orElseThrow(UserNotFoundException::new);
    }

    private MemberApplicationEntity applied(Long userId) {
        MemberApplicationEntity application = latest(userId);
        if (application == null) {
            throw new ConflictException(MemberErrorCode.APPLICATION_CLOSED);
        }
        return application;
    }

    private ServiceModeCode resolve(UserProfileEntity profile) {
        return serviceModeService.resolve(profile.getBirthDate(), profile.getSelectedMode());
    }

    private DatingApplicationDto.MyApplication toMine(UserProfileEntity profile) {
        return DatingApplicationDto.MyApplication.from(latest(profile.getId()), profile.canUseDating(now()));
    }
}
