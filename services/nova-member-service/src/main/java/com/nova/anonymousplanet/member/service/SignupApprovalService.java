package com.nova.anonymousplanet.member.service;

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
@RequiredArgsConstructor
public class SignupApprovalService {

    private final AccountInternalClient accountClient;
    private final UserProfileRepository userProfileRepository;
    private final ServiceModeService serviceModeService;
    private final NotificationService notificationService;
    private final Clock clock;
    private final MemberApplicationRepository applicationRepository;

    /** 프로필을 저장하면 가입 신청이 만들어진다 */
    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    public void open(NewProfileAccountSync.ProfileCreated event) {
        UserProfileEntity profile = findProfile(event.userId());
        if (profile.getApproval() == SignupApprovalCode.WAITING) {
            apply(profile.getId(), null);
        }
    }

    @Transactional
    public void approve(UserInfo operator, String userUuid) {
        UserProfileEntity profile = findWaiting(userUuid);
        MemberApplicationEntity application = current(profile);
        requireAdminIfEscalated(operator, application);
        approve(operator, profile, application);
    }

    /** 반려. 매니저가 30일·영구를 고르면 관리자에게 올리고 회원에게는 아무것도 보이지 않는다 */
    @Transactional
    public void reject(UserInfo operator, String userUuid, SignupApprovalDto.RejectRequest request) {
        UserProfileEntity profile = findWaiting(userUuid);
        MemberApplicationEntity application = current(profile);
        requireAdminIfEscalated(operator, application);
        RejectTypeCode type = request.type() == null ? RejectTypeCode.RETRY : request.type();
        String reason = request.reason().trim();
        AdminActivityContext.change("가입 승인", profile.getApproval().getDesc(), type.getDesc());
        if (type != RejectTypeCode.RETRY && !operator.isAdminOrAbove()) {
            if (request.opinion() == null || request.opinion().isBlank()) {
                throw new BadRequestException(MemberErrorCode.APPLICATION_NOTE_REQUIRED);
            }
            application.escalate(type, reason, request.opinion().trim(), operator.userId(), now());
        } else if (!application.isOpen()) {
            application.rewriteReason(reason, operator.userId(), now());
            reject(profile, reason);
        } else {
            application.reject(type, reason, operator.userId(), now());
            reject(profile, reason);
            blockIfPermanent(profile, type);
        }
        log.info("가입 반려 userUuid={}, type={}, operatorUuid={}", userUuid, type, operator.userUuid());
    }

    /** 매니저가 올린 반려를 관리자가 결정한다 */
    @Transactional
    public void decide(UserInfo operator, String userUuid, SignupApprovalDto.DecisionRequest request) {
        AdminPermissions.requireAdmin(operator);
        UserProfileEntity profile = findWaiting(userUuid);
        MemberApplicationEntity application = current(profile);
        if (application.getStatus() != ApplicationStatusCode.ESCALATED) {
            throw new ConflictException(MemberErrorCode.APPLICATION_CLOSED);
        }
        boolean noNote = request.note() == null || request.note().isBlank();
        if (request.decision() != SignupApprovalDto.Decision.UPHOLD && noNote
                || request.decision() == SignupApprovalDto.Decision.CHANGE && request.type() == null) {
            throw new BadRequestException(MemberErrorCode.APPLICATION_NOTE_REQUIRED);
        }
        String note = noNote ? null : request.note().trim();
        AdminActivityContext.change("올라온 반려", application.getRejectType().getDesc(), request.decision().name());
        switch (request.decision()) {
            case APPROVE -> {
                application.keepNote(note);
                approve(operator, profile, application);
            }
            case RETURN -> application.returnToManager(note, operator.userId(), now());
            case UPHOLD, CHANGE -> {
                application.keepNote(note);
                RejectTypeCode type = request.decision() == SignupApprovalDto.Decision.CHANGE ? request.type() : application.getRejectType();
                application.reject(type, application.getReason(), operator.userId(), now());
                reject(profile, application.getReason());
                blockIfPermanent(profile, type);
            }
        }
    }

    /** 심사 상세를 연다. 처음 연 관리자만 처리할 수 있고, 다른 관리자는 보기만 한다 */
    @Transactional
    public SignupApprovalDto.ReviewResponse review(UserInfo operator, String userUuid) {
        UserProfileEntity profile = userProfileRepository.findByUserUuidForUpdate(userUuid).orElseThrow(UserNotFoundException::new);
        boolean editable = false;
        if (profile.getApproval() != SignupApprovalCode.APPROVED) {
            MemberApplicationEntity application = current(profile);
            editable = application.isOpen() && application.assign(operator.userId(), now());
        }
        return new SignupApprovalDto.ReviewResponse(editable, applicationRepository
                .findByUserIdAndStageOrderByIdDesc(profile.getId(), ApplicationStageCode.SIGNUP).stream()
                .map(SignupApprovalDto.ApplicationResponse::from).toList());
    }

    @Transactional(readOnly = true)
    public SignupApprovalDto.ListResponse list(UserInfo operator, SignupApprovalDto.SearchRequest request) {
        if (request.appealOnly()) {
            AdminPermissions.requireAdmin(operator);
        }
        Pageable pageable = PageRequest.of(request.page(), request.size(), Sort.by("id"));
        Page<MemberApplicationEntity> page = request.appealOnly()
                ? applicationRepository.findByStageAndAppealStatus(ApplicationStageCode.SIGNUP, AppealStatusCode.WAITING, pageable)
                : applicationRepository.findByStageAndStatus(ApplicationStageCode.SIGNUP, request.status(), pageable);
        Map<ApplicationStatusCode, Long> counts = new EnumMap<>(ApplicationStatusCode.class);
        for (ApplicationStatusCode status : ApplicationStatusCode.values()) {
            counts.put(status, applicationRepository.countByStageAndStatus(ApplicationStageCode.SIGNUP, status));
        }
        Map<Long, UserProfileEntity> profiles = userProfileRepository.findAllById(page.map(MemberApplicationEntity::getUserId).toList()).stream()
                .collect(Collectors.toMap(UserProfileEntity::getId, Function.identity()));
        return new SignupApprovalDto.ListResponse(counts, page.getTotalElements(), page.stream()
                .filter(a -> profiles.containsKey(a.getUserId()))
                .map(a -> new SignupApprovalDto.Item(profiles.get(a.getUserId()).getUserUuid(), profiles.get(a.getUserId()).getNickname(),
                        a.getAttemptNo(), a.getStatus(), a.getRejectType(), a.getAppealStatus(), a.getCreatedAt()))
                .toList());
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

    @Transactional
    public void decideAppeal(UserInfo operator, String userUuid, boolean accept) {
        AdminPermissions.requireAdmin(operator);
        UserProfileEntity profile = findWaiting(userUuid);
        MemberApplicationEntity application = current(profile);
        AdminActivityContext.change("반려 이의", "확인 대기", accept ? "받아들임" : "받아들이지 않음");
        // 다른 관리자가 있는지는 member 가 알 수 없어, 자기 결정을 다시 보는 것은 최고관리자만 허용한다
        application.decideAppeal(accept, operator.userId(), operator.userRole() != UserRoleCode.SYSTEM, now());
        if (accept) {
            profile.approve(serviceModeService.resolve(profile.getBirthDate(), profile.getSelectedMode()));
            notificationService.notify(profile.getId(), NotificationTypeCode.SIGNUP_APPROVED, null, null, null);
            accountClient.unblockSignup(profile.getId());
            accountClient.approve(profile.getId());
        } else {
            notificationService.notify(profile.getId(), NotificationTypeCode.SIGNUP_REJECTED, null, null, null);
        }
    }

    private void approve(UserInfo operator, UserProfileEntity profile, MemberApplicationEntity application) {
        if (!application.isOpen()) { // 바로 재신청 반려를 관리자가 뒤집는 경우
            application = apply(profile.getId(), application);
        }
        application.approve(operator.userId(), now());
        AdminActivityContext.change("가입 승인", profile.getApproval().getDesc(), "승인");
        profile.approve(serviceModeService.resolve(profile.getBirthDate(), profile.getSelectedMode()));
        notificationService.notify(profile.getId(), NotificationTypeCode.SIGNUP_APPROVED, null, null, null);
        accountClient.approve(profile.getId()); // 계정 변경(승인·로그아웃)은 마지막에
        log.info("가입 승인 userUuid={}, operatorUuid={}", profile.getUserUuid(), operator.userUuid());
    }

    private void reject(UserProfileEntity profile, String reason) {
        profile.reject(reason, now());
        notificationService.notify(profile.getId(), NotificationTypeCode.SIGNUP_REJECTED, null, null, null);
    }

    private void blockIfPermanent(UserProfileEntity profile, RejectTypeCode type) {
        if (type == RejectTypeCode.PERMANENT) {
            accountClient.blockSignup(profile.getId()); // 계정 변경은 마지막에
        }
    }

    private static void requireAdminIfEscalated(UserInfo operator, MemberApplicationEntity application) {
        if (application.getStatus() == ApplicationStatusCode.ESCALATED) {
            AdminPermissions.requireAdmin(operator);
        }
    }

    private MemberApplicationEntity latest(Long userId) {
        return applicationRepository.findFirstByUserIdAndStageOrderByIdDesc(userId, ApplicationStageCode.SIGNUP).orElse(null);
    }

    /** 신청 표가 생기기 전의 대기 회원은 여기서 신청을 만든다 */
    private MemberApplicationEntity current(UserProfileEntity profile) {
        MemberApplicationEntity application = latest(profile.getId());
        return application == null ? apply(profile.getId(), null) : application;
    }

    private MemberApplicationEntity apply(Long userId, MemberApplicationEntity previous) {
        return applicationRepository.save(MemberApplicationEntity.apply(userId, ApplicationStageCode.SIGNUP, previous, LocalDate.now(clock)));
    }

    private SignupApprovalDto.MyApproval toMine(UserProfileEntity profile) {
        return SignupApprovalDto.MyApproval.from(profile, latest(profile.getId()));
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }

    /** 프로필 행을 먼저 잠가, 두 관리자가 동시에 눌러도 하나씩 처리한다. 없거나 탈퇴한 회원, 관리자 계정은 404 */
    private UserProfileEntity findWaiting(String userUuid) {
        UserProfileEntity profile = userProfileRepository.findByUserUuidForUpdate(userUuid).orElseThrow(UserNotFoundException::new);
        AccountInternalDto.State account = accountClient.getState(profile.getId());
        if (account.role() != UserRoleCode.USER || account.status() == UserStatusCode.WITHDRAWN) {
            throw new UserNotFoundException();
        }
        if (account.status() != UserStatusCode.PENDING) {
            throw new ConflictException(MemberErrorCode.SIGNUP_NOT_WAITING);
        }
        return profile;
    }

    private UserProfileEntity findProfile(Long userId) {
        return userProfileRepository.findById(userId).orElseThrow(UserNotFoundException::new);
    }
}
