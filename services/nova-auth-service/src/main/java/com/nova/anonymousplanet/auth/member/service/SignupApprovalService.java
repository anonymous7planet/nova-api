package com.nova.anonymousplanet.auth.member.service;

import com.nova.anonymousplanet.auth.member.constant.NotificationTypeCode;
import com.nova.anonymousplanet.auth.entity.UserEntity;
import com.nova.anonymousplanet.auth.exception.AuthErrorCode;
import com.nova.anonymousplanet.auth.exception.user.UserNotFoundException;
import com.nova.anonymousplanet.auth.member.constant.SignupApprovalCode;
import com.nova.anonymousplanet.auth.member.dto.v1.SignupApprovalDto;
import com.nova.anonymousplanet.auth.member.entity.SignupLimitEntity;
import com.nova.anonymousplanet.auth.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.auth.member.repository.SignupLimitRepository;
import com.nova.anonymousplanet.auth.member.repository.UserProfileRepository;
import com.nova.anonymousplanet.auth.repository.UserRepository;
import com.nova.anonymousplanet.auth.service.TokenService;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.core.exception.category.ConflictException;
import com.nova.anonymousplanet.security.activity.AdminActivityContext;
import com.nova.anonymousplanet.security.context.UserInfo;
import com.nova.anonymousplanet.security.permission.AdminPermissions;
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

    private final SignupLimitRepository signupLimitRepository;
    private final UserRepository userRepository;
    private final UserProfileRepository userProfileRepository;
    private final ServiceModeService serviceModeService;
    private final TokenService tokenService;
    private final NotificationService notificationService;
    private final Clock clock;

    @Transactional(readOnly = true)
    public boolean isRequired() {
        return findSetting().isApprovalRequired();
    }

    /** 켜기·끄기 (관리자 이상). 앞으로 가입할 회원에게만 적용한다. 꺼도 이미 기다리는 회원은 승인·반려해야 한다 */
    @Transactional
    public SignupApprovalDto.SettingResponse changeSetting(UserInfo operator, boolean required) {
        AdminPermissions.requireAdmin(operator);
        SignupLimitEntity setting = signupLimitRepository.findForUpdate().orElseThrow(SignupApprovalService::missingRow);
        AdminActivityContext.change("가입 승인제", text(setting.isApprovalRequired()), text(required));
        setting.changeApprovalRequired(required);
        log.info("가입 승인제 변경 adminUuid={}, required={}", operator.userUuid(), required);
        return new SignupApprovalDto.SettingResponse(required);
    }

    /** 승인 (매니저 이상). 반려한 회원도 승인할 수 있다. 로그인 정보에 옛 상태가 있으므로 다시 로그인하게 한다 */
    @Transactional
    public void approve(UserInfo operator, String userUuid) {
        UserProfileEntity profile = findWaiting(userUuid);
        UserEntity user = profile.getUser();
        AdminActivityContext.change("가입 승인", profile.getApproval().getDesc(), "승인");
        user.approveRegistration();
        profile.approve(serviceModeService.resolve(profile.getBirthDate(), profile.getSelectedMode()));
        tokenService.logoutAll(user.getUuid());
        notificationService.notify(user.getId(), NotificationTypeCode.SIGNUP_APPROVED, null, null, null);
        log.info("가입 승인 userUuid={}, operatorUuid={}", userUuid, operator.userUuid());
    }

    /** 반려 (매니저 이상). 이미 반려한 회원이면 사유와 일시를 새로 적는다 */
    @Transactional
    public void reject(UserInfo operator, String userUuid, String reason) {
        UserProfileEntity profile = findWaiting(userUuid);
        AdminActivityContext.change("가입 승인", profile.getApproval().getDesc(), SignupApprovalCode.REJECTED.getDesc());
        profile.reject(reason.trim(), LocalDateTime.now(clock));
        notificationService.notify(profile.getUser().getId(), NotificationTypeCode.SIGNUP_REJECTED, null, null, null);
        log.info("가입 반려 userUuid={}, operatorUuid={}", userUuid, operator.userUuid());
    }

    @Transactional(readOnly = true)
    public SignupApprovalDto.MyApproval getMyApproval(Long userId) {
        return SignupApprovalDto.MyApproval.from(findProfile(userId));
    }

    /** 반려된 회원이 다시 신청한다. 반려 상태가 아니면 아무것도 바꾸지 않는다 */
    @Transactional
    public SignupApprovalDto.MyApproval reapply(Long userId) {
        userRepository.findForUpdate(userId).orElseThrow(UserNotFoundException::new); // 동시에 누른 승인·반려가 끝나기를 기다린다
        UserProfileEntity profile = findProfile(userId);
        if (profile.getApproval() == SignupApprovalCode.REJECTED) {
            profile.clearRejection();
            log.info("가입 다시 신청 userUuid={}", profile.getUser().getUuid());
        }
        return SignupApprovalDto.MyApproval.from(profile);
    }

    /** 회원을 먼저 잠근 뒤 읽어, 두 관리자가 동시에 눌러도 하나씩 처리한다. 없거나 탈퇴한 회원, 관리자 계정은 404 */
    private UserProfileEntity findWaiting(String userUuid) {
        UserEntity user = userRepository.findByUuidForUpdate(userUuid)
                .filter(found -> found.getRole() == UserRoleCode.USER && found.getStatus() != UserStatusCode.WITHDRAWN)
                .orElseThrow(UserNotFoundException::new);
        if (user.getStatus() != UserStatusCode.PENDING) {
            throw new ConflictException(AuthErrorCode.SIGNUP_NOT_WAITING);
        }
        return findProfile(user.getId());
    }

    private UserProfileEntity findProfile(Long userId) {
        return userProfileRepository.findById(userId).orElseThrow(UserNotFoundException::new);
    }

    private SignupLimitEntity findSetting() {
        return signupLimitRepository.findById(SignupLimitEntity.ID).orElseThrow(SignupApprovalService::missingRow);
    }

    private static String text(boolean required) {
        return required ? "켜짐" : "꺼짐";
    }

    private static IllegalStateException missingRow() {
        return new IllegalStateException("tb_signup_limit 에 설정 줄(id = 1)이 없습니다");
    }
}
