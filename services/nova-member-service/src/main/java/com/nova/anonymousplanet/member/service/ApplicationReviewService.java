package com.nova.anonymousplanet.member.service;

import com.nova.anonymousplanet.core.exception.category.ForbiddenException;
import java.time.ZoneId;
import java.time.Period;
import java.util.HashMap;
import java.util.Objects;
import java.util.List;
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
 * 승인 신청 심사의 공통 흐름 (F-03). 승인·반려·올리기·결정·심사 잠금·목록·이의 처리는 단계가 달라도 같다.
 * 단계마다 다른 것(누구를 심사할 수 있는지, 승인·반려하면 무엇이 바뀌는지)은 자식이 정한다
 */
@Slf4j
public abstract class ApplicationReviewService {

    protected final UserProfileRepository userProfileRepository;
    protected final MemberApplicationRepository applicationRepository;
    protected final NotificationService notificationService;
    protected final Clock clock;
    private final ApplicationItems items;
    private final ReviewerAssigner assigner;
    private final AccountInternalClient pastAccountClient;

    protected ApplicationReviewService(UserProfileRepository userProfileRepository, MemberApplicationRepository applicationRepository,
                                       NotificationService notificationService, Clock clock,
                                       ApplicationItems items, ReviewerAssigner assigner, AccountInternalClient pastAccountClient) {
        this.pastAccountClient = pastAccountClient;
        this.userProfileRepository = userProfileRepository;
        this.applicationRepository = applicationRepository;
        this.notificationService = notificationService;
        this.clock = clock;
        this.items = items;
        this.assigner = assigner;
    }

    private static final ZoneId DAY_ZONE = ZoneId.of("Asia/Seoul");

    protected abstract ApplicationStageCode stage();

    /** 지금 승인·반려할 수 있는 회원인지. 아니면 예외 */
    protected abstract void requireReviewable(UserProfileEntity profile);

    /** 심사 화면에서 처리 버튼을 보여 줄 신청이 있는지 */
    protected abstract boolean isUnderReview(UserProfileEntity profile);

    protected abstract MemberApplicationEntity current(UserProfileEntity profile);

    protected abstract void onApprove(UserProfileEntity profile);

    protected abstract void onReject(UserProfileEntity profile, String reason);

    /** 영구 반려에 따르는 추가 처리. 계정을 바꾸므로 마지막에 부른다 */
    protected void onPermanentReject(UserProfileEntity profile) {
    }

    protected void onAppealAccepted(UserProfileEntity profile) {
        onApprove(profile);
    }

    protected abstract void onAppealDeclined(UserProfileEntity profile);

    @Transactional
    public void approve(UserInfo operator, String userUuid) {
        UserProfileEntity profile = findForReview(userUuid);
        MemberApplicationEntity application = current(profile);
        requirePermission(operator, application);
        approve(operator, profile, application);
    }

    /** 반려. 매니저가 30일·영구를 고르면 관리자에게 올리고 회원에게는 아무것도 보이지 않는다 */
    @Transactional
    public void reject(UserInfo operator, String userUuid, SignupApprovalDto.RejectRequest request) {
        UserProfileEntity profile = findForReview(userUuid);
        MemberApplicationEntity application = current(profile);
        requirePermission(operator, application);
        RejectTypeCode type = request.type() == null ? RejectTypeCode.RETRY : request.type();
        String reason = request.reason().trim();
        AdminActivityContext.change(stageName() + " 승인", "심사 중", type.getDesc());
        application.categorize(request.category());
        if (type != RejectTypeCode.RETRY && !operator.isAdminOrAbove()) {
            if (request.opinion() == null || request.opinion().isBlank()) {
                throw new BadRequestException(MemberErrorCode.APPLICATION_NOTE_REQUIRED);
            }
            application.escalate(type, reason, request.opinion().trim(), operator.userId(), now());
        } else if (!application.isOpen()) {
            application.rewriteReason(reason, operator.userId(), now());
            onReject(profile, reason);
        } else {
            application.reject(type, reason, operator.userId(), now());
            application.keepItemHashes(items.hashes(profile));
            keepPhotos(application, type);
            onReject(profile, reason);
            if (type == RejectTypeCode.PERMANENT) {
                onPermanentReject(profile);
            }
        }
        log.info("{} 반려 userUuid={}, type={}, operatorUuid={}", stageName(), userUuid, type, operator.userUuid());
    }

    /** 매니저가 올린 반려를 관리자가 결정한다 */
    @Transactional
    public void decide(UserInfo operator, String userUuid, SignupApprovalDto.DecisionRequest request) {
        AdminPermissions.requireAdmin(operator);
        UserProfileEntity profile = findForReview(userUuid);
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
                application.keepItemHashes(items.hashes(profile));
                keepPhotos(application, type);
                onReject(profile, application.getReason());
                if (type == RejectTypeCode.PERMANENT) {
                onPermanentReject(profile);
            }
            }
        }
    }

    /** 심사 상세를 연다. 처음 연 관리자만 처리할 수 있고, 다른 관리자는 보기만 한다 */
    @Transactional
    public SignupApprovalDto.ReviewResponse review(UserInfo operator, String userUuid) {
        UserProfileEntity profile = userProfileRepository.findByUserUuidForUpdate(userUuid).orElseThrow(UserNotFoundException::new);
        boolean editable = false;
        if (isUnderReview(profile)) {
            MemberApplicationEntity application = current(profile);
            editable = application.isOpen() && canProcess(operator, application) && application.view(operator.userId(), now());
        }
        List<MemberApplicationEntity> history = applicationRepository.findByUserIdAndStageOrderByIdDesc(profile.getId(), stage());
        return new SignupApprovalDto.ReviewResponse(editable, history.stream().map(SignupApprovalDto.ApplicationResponse::from).toList(),
                changedItems(profile, history), history.isEmpty() ? null : names().get(history.getFirst().getAssigneeId()),
                pastAccounts(profile.getId()), previousPhotos(history));
    }

    /** 지난번 반려 때와 달라진 항목. 다시 신청한 적이 없거나 지난 기록에 해시가 없으면 null */
    private List<String> changedItems(UserProfileEntity profile, List<MemberApplicationEntity> history) {
        String before = history.stream().skip(1).map(MemberApplicationEntity::getItemHashes).filter(Objects::nonNull).findFirst().orElse(null);
        return before == null ? null : ApplicationItems.changed(before, items.hashes(profile));
    }

    @Transactional(readOnly = true)
    public SignupApprovalDto.ListResponse list(UserInfo operator, SignupApprovalDto.SearchRequest request) {
        if (request.appealOnly()) {
            AdminPermissions.requireAdmin(operator);
        }
        Pageable pageable = PageRequest.of(request.page(), request.size(), Sort.by("id"));
        SignupApprovalDto.AssigneeFilter filter = request.assignee();
        boolean any = filter == null;
        boolean none = filter == SignupApprovalDto.AssigneeFilter.NONE;
        boolean mine = filter == SignupApprovalDto.AssigneeFilter.ME;
        boolean others = filter == SignupApprovalDto.AssigneeFilter.OTHER;
        int attempt = request.attempt() == null ? 0 : request.attempt().ordinal() + 1;
        boolean anyAge = request.minAge() == null && request.maxAge() == null;
        LocalDate today = LocalDate.now(clock.withZone(DAY_ZONE));
        LocalDate bornUntil = today.minusYears(request.minAge() == null ? 0 : request.minAge());
        LocalDate bornAfter = today.minusYears((request.maxAge() == null ? 120 : request.maxAge()) + 1L);
        Page<MemberApplicationEntity> page = request.appealOnly()
                ? applicationRepository.searchAppeals(stage(), AppealStatusCode.WAITING, any, none, mine, others, operator.userId(), attempt, anyAge, bornAfter, bornUntil, pageable)
                : applicationRepository.search(stage(), request.status(), any, none, mine, others, operator.userId(), attempt, anyAge, bornAfter, bornUntil, pageable);
        Map<ApplicationStatusCode, Long> counts = new EnumMap<>(ApplicationStatusCode.class);
        for (ApplicationStatusCode status : ApplicationStatusCode.values()) {
            counts.put(status, applicationRepository.countByStageAndStatus(stage(), status));
        }
        Map<Long, UserProfileEntity> profiles = userProfileRepository.findAllById(page.map(MemberApplicationEntity::getUserId).toList()).stream()
                .collect(Collectors.toMap(UserProfileEntity::getId, Function.identity()));
        Map<Long, String> names = names();
        return new SignupApprovalDto.ListResponse(counts, page.getTotalElements(), page.stream()
                .filter(a -> profiles.containsKey(a.getUserId()))
                .map(a -> new SignupApprovalDto.Item(profiles.get(a.getUserId()).getUserUuid(), profiles.get(a.getUserId()).getNickname(),
                        a.getAttemptNo(), a.getStatus(), a.getRejectType(), a.getAppealStatus(), a.getCreatedAt(), names.get(a.getAssigneeId()), a.isInReview(now()),
                        age(profiles.get(a.getUserId()).getBirthDate(), today)))
                .toList());
    }

    @Transactional
    public void decideAppeal(UserInfo operator, String userUuid, boolean accept) {
        AdminPermissions.requireAdmin(operator);
        UserProfileEntity profile = findForReview(userUuid);
        MemberApplicationEntity application = current(profile);
        AdminActivityContext.change("반려 이의", "확인 대기", accept ? "받아들임" : "받아들이지 않음");
        // 처음 결정한 사람은 다른 관리자가 본다. 다른 관리자·최고관리자가 없는 최고관리자만 스스로 처리하고 기록에 남긴다
        boolean self = operator.userId().equals(application.getDecidedBy());
        boolean alone = self && operator.userRole() == UserRoleCode.SYSTEM && assigner.reviewers().stream()
                .noneMatch(r -> !r.userId().equals(operator.userId()) && (r.role() == UserRoleCode.SYSTEM || r.role() == UserRoleCode.ADMIN));
        application.decideAppeal(accept, operator.userId(), !alone, now());
        if (alone) {
            AdminActivityContext.change("이의 처리자", "처음 결정한 관리자", "본인 (다른 관리자 없음)");
        }
        if (accept) {
            onAppealAccepted(profile);
        } else {
            onAppealDeclined(profile);
        }
    }

    private void approve(UserInfo operator, UserProfileEntity profile, MemberApplicationEntity application) {
        if (!application.isOpen()) { // 바로 재신청 반려를 관리자가 뒤집는 경우
            application = apply(profile.getId(), application);
        }
        application.approve(operator.userId(), now());
        items.releasePhotos(profile.getId(), stage());
        AdminActivityContext.change(stageName() + " 승인", "심사 중", "승인");
        onApprove(profile);
        log.info("{} 승인 userUuid={}, operatorUuid={}", stageName(), profile.getUserUuid(), operator.userUuid());
    }

    /** 영구 반려는 다시 심사하지 않으므로 남기지 않는다 */
    private void keepPhotos(MemberApplicationEntity application, RejectTypeCode type) {
        if (type == RejectTypeCode.PERMANENT) {
            items.releasePhotos(application.getUserId(), stage());
        } else {
            items.keepPhotos(application);
        }
    }

    /** 이전 심사에서 남긴 사진 파일 이름 (최근 반려의 것) */
    private List<String> previousPhotos(List<MemberApplicationEntity> history) {
        return history.stream().map(MemberApplicationEntity::keptPhotos).filter(keys -> !keys.isEmpty()).findFirst().orElse(List.of())
                .stream().map(key -> key.substring(key.indexOf('/') + 1)).toList();
    }

    /** 올라온 반려는 관리자 이상, 그 밖에는 담당자와 최고관리자만 */
    private static boolean canProcess(UserInfo operator, MemberApplicationEntity application) {
        return application.getStatus() == ApplicationStatusCode.ESCALATED ? operator.isAdminOrAbove()
                : operator.isSuperAdmin() || operator.userId().equals(application.getAssigneeId());
    }

    private static void requirePermission(UserInfo operator, MemberApplicationEntity application) {
        if (application.getStatus() == ApplicationStatusCode.ESCALATED) {
            AdminPermissions.requireAdmin(operator);
        } else if (!canProcess(operator, application)) {
            throw new ForbiddenException(MemberErrorCode.APPLICATION_NOT_ASSIGNED);
        }
    }

    private static Integer age(LocalDate birthDate, LocalDate today) {
        return birthDate == null ? null : Period.between(birthDate, today).getYears();
    }

    /** 담당자를 바꿀 때 고를 수 있는 계정 */
    public List<SignupApprovalDto.Assignee> assignees(UserInfo operator) {
        AdminPermissions.requireSuperAdmin(operator);
        return assigner.reviewers().stream().map(r -> new SignupApprovalDto.Assignee(r.loginId(), r.name(), r.role())).toList();
    }

    /** 최고관리자가 처리 전 신청의 담당자를 바꾼다 */
    @Transactional
    public void changeAssignee(UserInfo operator, String userUuid, String loginId) {
        AdminPermissions.requireSuperAdmin(operator);
        UserProfileEntity profile = findForReview(userUuid);
        MemberApplicationEntity application = current(profile);
        if (!application.isOpen()) {
            throw new ConflictException(MemberErrorCode.APPLICATION_CLOSED);
        }
        AccountInternalDto.Reviewer next = assigner.reviewers().stream().filter(r -> r.loginId().equals(loginId))
                .filter(r -> stage() != ApplicationStageCode.MATCH || r.role() != UserRoleCode.MANAGER).findFirst()
                .orElseThrow(() -> new BadRequestException(MemberErrorCode.ASSIGNEE_NOT_AVAILABLE));
        AdminActivityContext.change(stageName() + " 담당자", names().get(application.getAssigneeId()), display(next));
        application.assign(next.userId(), now());
    }

    /** 계정 번호 → "이름(아이디)" */
    private Map<Long, String> names() {
        Map<Long, String> names = new HashMap<>(); // get(null) 을 허용해야 한다
        try {
            assigner.reviewers().forEach(r -> names.put(r.userId(), display(r)));
        } catch (RuntimeException e) {
            log.warn("담당자 이름을 읽지 못함", e); // 이름이 없어도 목록과 심사는 열린다
        }
        return names;
    }

    private static String display(AccountInternalDto.Reviewer reviewer) {
        return reviewer.name() + "(" + reviewer.loginId() + ")";
    }

    protected MemberApplicationEntity latest(Long userId) {
        return applicationRepository.findFirstByUserIdAndStageOrderByIdDesc(userId, stage()).orElse(null);
    }

    protected MemberApplicationEntity apply(Long userId, MemberApplicationEntity previous) {
        MemberApplicationEntity application = MemberApplicationEntity.apply(userId, stage(), previous, LocalDate.now(clock));
        assigner.assignNew(application);
        return applicationRepository.save(application);
    }

    protected LocalDateTime now() {
        return LocalDateTime.now(clock);
    }

    private String stageName() {
        return stage() == ApplicationStageCode.SIGNUP ? "가입" : "소개팅";
    }

    /** 프로필 행을 먼저 잠가, 두 관리자가 동시에 눌러도 하나씩 처리한다 */
    private List<SignupApprovalDto.PastAccountResponse> pastAccounts(Long userId) {
        return pastAccountClient.getPastAccounts(userId).accounts().stream()
                .map(past -> new SignupApprovalDto.PastAccountResponse(past.joinedAt(), past.withdrawnAt(),
                        applicationRepository.findByUserIdOrderByIdDesc(past.userId()).stream().map(SignupApprovalDto.ApplicationResponse::from).toList()))
                .toList();
    }

    private UserProfileEntity findForReview(String userUuid) {
        UserProfileEntity profile = userProfileRepository.findByUserUuidForUpdate(userUuid).orElseThrow(UserNotFoundException::new);
        requireReviewable(profile);
        return profile;
    }
}
