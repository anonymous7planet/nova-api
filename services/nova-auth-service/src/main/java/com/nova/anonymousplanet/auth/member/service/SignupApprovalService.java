package com.nova.anonymousplanet.auth.member.service;

import com.nova.anonymousplanet.client.account.AccountInternalDto;
import com.nova.anonymousplanet.client.account.AccountInternalClient;
import com.nova.anonymousplanet.auth.member.constant.NotificationTypeCode;
import com.nova.anonymousplanet.auth.exception.AuthErrorCode;
import com.nova.anonymousplanet.auth.exception.user.UserNotFoundException;
import com.nova.anonymousplanet.auth.member.constant.SignupApprovalCode;
import com.nova.anonymousplanet.auth.member.dto.v1.SignupApprovalDto;
import com.nova.anonymousplanet.auth.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.auth.member.repository.UserProfileRepository;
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
 * packageName : com.nova.anonymousplanet.auth.member.service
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
@RequiredArgsConstructor
public class SignupApprovalService {

    private final AccountInternalClient accountClient;
    private final UserProfileRepository userProfileRepository;
    private final ServiceModeService serviceModeService;
    private final NotificationService notificationService;
    private final Clock clock;

    @Transactional
    public void approve(UserInfo operator, String userUuid) {
        UserProfileEntity profile = findWaiting(userUuid);
        AdminActivityContext.change("가입 승인", profile.getApproval().getDesc(), "승인");
        profile.approve(serviceModeService.resolve(profile.getBirthDate(), profile.getSelectedMode()));
        notificationService.notify(profile.getId(), NotificationTypeCode.SIGNUP_APPROVED, null, null, null);
        accountClient.approve(profile.getId()); // 계정 변경(승인·로그아웃)은 마지막에
        log.info("가입 승인 userUuid={}, operatorUuid={}", userUuid, operator.userUuid());
    }

    /** 반려 (매니저 이상). 이미 반려한 회원이면 사유와 일시를 새로 적는다 */
    @Transactional
    public void reject(UserInfo operator, String userUuid, String reason) {
        UserProfileEntity profile = findWaiting(userUuid);
        AdminActivityContext.change("가입 승인", profile.getApproval().getDesc(), SignupApprovalCode.REJECTED.getDesc());
        profile.reject(reason.trim(), LocalDateTime.now(clock));
        notificationService.notify(profile.getId(), NotificationTypeCode.SIGNUP_REJECTED, null, null, null);
        log.info("가입 반려 userUuid={}, operatorUuid={}", userUuid, operator.userUuid());
    }

    @Transactional(readOnly = true)
    public SignupApprovalDto.MyApproval getMyApproval(Long userId) {
        return SignupApprovalDto.MyApproval.from(findProfile(userId));
    }

    /** 반려된 회원이 다시 신청한다. 반려 상태가 아니면 아무것도 바꾸지 않는다 */
    @Transactional
    public SignupApprovalDto.MyApproval reapply(Long userId) {
        // 프로필 행을 잠가, 동시에 누른 승인·반려가 끝나기를 기다린다
        UserProfileEntity profile = userProfileRepository.findForUpdate(userId).orElseThrow(UserNotFoundException::new);
        if (profile.getApproval() == SignupApprovalCode.REJECTED) {
            profile.clearRejection();
            log.info("가입 다시 신청 userUuid={}", profile.getUserUuid());
        }
        return SignupApprovalDto.MyApproval.from(profile);
    }

    /** 프로필 행을 먼저 잠가, 두 관리자가 동시에 눌러도 하나씩 처리한다. 없거나 탈퇴한 회원, 관리자 계정은 404 */
    private UserProfileEntity findWaiting(String userUuid) {
        UserProfileEntity profile = userProfileRepository.findByUserUuidForUpdate(userUuid).orElseThrow(UserNotFoundException::new);
        AccountInternalDto.State account = accountClient.getState(profile.getId());
        if (account.role() != UserRoleCode.USER || account.status() == UserStatusCode.WITHDRAWN) {
            throw new UserNotFoundException();
        }
        if (account.status() != UserStatusCode.PENDING) {
            throw new ConflictException(AuthErrorCode.SIGNUP_NOT_WAITING);
        }
        return profile;
    }

    private UserProfileEntity findProfile(Long userId) {
        return userProfileRepository.findById(userId).orElseThrow(UserNotFoundException::new);
    }
}
