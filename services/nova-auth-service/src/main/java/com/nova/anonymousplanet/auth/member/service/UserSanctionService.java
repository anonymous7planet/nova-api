package com.nova.anonymousplanet.auth.member.service;

import com.nova.anonymousplanet.auth.service.AccountEvent;
import org.springframework.context.ApplicationEventPublisher;
import com.nova.anonymousplanet.auth.member.constant.NotificationTypeCode;
import com.nova.anonymousplanet.auth.entity.UserEntity;
import com.nova.anonymousplanet.auth.exception.AuthErrorCode;
import com.nova.anonymousplanet.auth.exception.user.UserNotFoundException;
import com.nova.anonymousplanet.auth.member.constant.SanctionTypeCode;
import com.nova.anonymousplanet.auth.member.dto.v1.SanctionDto;
import com.nova.anonymousplanet.auth.member.entity.UserReportEntity;
import com.nova.anonymousplanet.auth.member.entity.UserSanctionEntity;
import com.nova.anonymousplanet.auth.member.repository.UserSanctionRepository;
import com.nova.anonymousplanet.auth.repository.UserRepository;
import com.nova.anonymousplanet.auth.service.TokenService;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.core.exception.category.ConflictException;
import com.nova.anonymousplanet.core.exception.category.NotFoundException;
import com.nova.anonymousplanet.core.model.response.NovaPagingResponse;
import com.nova.anonymousplanet.persistence.util.paging.NovaPagingUtils;
import com.nova.anonymousplanet.security.activity.AdminActivityContext;
import com.nova.anonymousplanet.security.context.UserInfo;
import com.nova.anonymousplanet.security.permission.AdminPermissions;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.service
 * fileName : UserSanctionService
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 확정된 신고를 점수로 세어 경고·정지하고, 취소하면 되돌린다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserSanctionService {

    private final UserSanctionRepository userSanctionRepository;
    private final UserRepository userRepository;
    private final TokenService tokenService;
    private final NotificationService notificationService;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;

    /**
     * 확정된 신고 1건의 제재를 적용한다. 신고를 확정하는 트랜잭션(READ_COMMITTED) 안에서 부른다.
     * 회원을 먼저 잠가, 같은 회원의 신고를 동시에 확정해도 점수가 빠지지 않게 한다.
     */
    @Transactional
    public void apply(UserReportEntity report) {
        UserEntity user = lock(report.getReportedUserId());
        LocalDateTime now = LocalDateTime.now(clock);
        int total = Math.toIntExact(currentPoints(user.getId()) + report.getViolationPoints());
        SanctionPolicy policy = SanctionPolicy.of(total);
        LocalDateTime endsAt = policy.endsAt(now);
        UserSanctionEntity sanction = userSanctionRepository.save(UserSanctionEntity.builder()
                .userId(user.getId()).reportId(report.getId())
                .violationCode(report.getViolationCode()).points(report.getViolationPoints()).totalPoints(total)
                .type(policy.type()).startedAt(now).endsAt(endsAt)
                .build());
        notificationService.notify(user.getId(), NotificationTypeCode.SANCTIONED, null, null, sanction.getId());
        AdminActivityContext.change("위반 점수", String.valueOf(total - report.getViolationPoints()), String.valueOf(total));
        if (endsAt != null && canExtend(user, endsAt)) {
            user.suspendUntil(report.getViolationCode().getDesc(), now, endsAt);
            publishStatus(user);
            tokenService.logoutAll(user.getUuid());
        }
        log.info("회원 제재 userUuid={}, reportId={}, type={}, totalPoints={}", user.getUuid(), report.getId(), policy.type(), total);
    }

    /** 탈퇴한 회원은 두고, 기간이 없거나 더 긴 정지를 짧게 바꾸지 않는다 */
    private static boolean canExtend(UserEntity user, LocalDateTime endsAt) {
        if (user.getStatus() == UserStatusCode.SUSPENDED) {
            return user.getSuspendedUntil() != null && user.getSuspendedUntil().isBefore(endsAt);
        }
        return user.getStatus() != UserStatusCode.WITHDRAWN;
    }

    /** 최근 2년 점수 합계 */
    @Transactional(readOnly = true)
    public long currentPoints(Long userId) {
        return userSanctionRepository.sumPoints(userId, LocalDateTime.now(clock).minusYears(SanctionPolicy.POINT_YEARS));
    }

    @Transactional(readOnly = true)
    public NovaPagingResponse<SanctionDto.SanctionResponse> getSanctions(String userUuid, SanctionTypeCode type, int page, int size) {
        return NovaPagingUtils.from(userSanctionRepository.search(userUuid, type, PageRequest.of(page, size)), SanctionDto.SanctionResponse::from);
    }

    /** 신고로 받은 제재. 없으면 null */
    @Transactional(readOnly = true)
    public SanctionDto.SanctionResponse findByReport(Long reportId) {
        return userSanctionRepository.findRowByReportId(reportId).map(SanctionDto.SanctionResponse::from).orElse(null);
    }

    @Transactional(readOnly = true)
    public SanctionDto.MySanctions getMySanctions(Long userId) {
        List<UserSanctionEntity> sanctions = userSanctionRepository.findByUserIdAndCancelledAtIsNullOrderByIdAsc(userId);
        return new SanctionDto.MySanctions(currentPoints(userId), sanctions.reversed().stream().map(SanctionDto.MySanction::from).toList());
    }

    /**
     * 제재 취소 (관리자 이상, 영구 정지는 최고관리자만).
     * 1. 이 제재의 점수를 빼고, 뒤에 받은 제재를 줄어든 합계로 다시 맞춘다
     * 2. 제재 때문에 정지 중이면 남은 제재 중 가장 늦은 종료일로 줄이고, 남은 정지가 없으면 푼다
     */
    @Transactional(isolation = Isolation.READ_COMMITTED) // 회원을 잠근 뒤에 방금 끝난 다른 변경까지 보이게 한다
    public SanctionDto.SanctionResponse cancel(UserInfo operator, Long sanctionId, String reason) {
        AdminPermissions.requireAdmin(operator);
        UserEntity user = lockOwner(sanctionId);
        UserSanctionEntity sanction = find(sanctionId);
        if (sanction.isCancelled()) {
            throw new ConflictException(AuthErrorCode.SANCTION_NOT_CHANGEABLE);
        }
        boolean permanent = sanction.getType() == SanctionTypeCode.PERMANENT;
        if (permanent) {
            AdminPermissions.requireSuperAdmin(operator);
        }
        LocalDateTime now = LocalDateTime.now(clock);
        sanction.cancel(operator.userId(), reason.trim(), now);
        AdminActivityContext.change("제재", sanction.getType().getDesc(), "취소");
        notificationService.withdraw(user.getId(), NotificationTypeCode.SANCTIONED, sanctionId);

        List<UserSanctionEntity> remaining = userSanctionRepository.findByUserIdAndCancelledAtIsNullOrderByIdAsc(user.getId()).stream()
                .filter(other -> !other.isCancelled()).toList();
        remaining.stream().filter(other -> other.getId() > sanctionId).forEach(other -> recalculate(other, remaining));

        // 기간이 없는 정지는 이 영구 정지로 생긴 것만 되돌린다 (관리자가 따로 건 정지는 그대로)
        boolean bySanction = user.getSuspendedUntil() != null || (permanent && Objects.equals(user.getSuspendedAt(), sanction.getPermanentAt()));
        if (user.getStatus() == UserStatusCode.SUSPENDED && bySanction) {
            restore(user, remaining, now);
            publishStatus(user);
        }
        return getSanction(sanctionId);
    }

    private static void recalculate(UserSanctionEntity target, List<UserSanctionEntity> remaining) {
        if (target.getType() == SanctionTypeCode.PERMANENT) {
            return; // 최고관리자가 결정한 것이라 자동으로 바꾸지 않는다
        }
        LocalDateTime since = target.getStartedAt().minusYears(SanctionPolicy.POINT_YEARS);
        int total = remaining.stream()
                .filter(other -> other.getId() <= target.getId() && other.getStartedAt().isAfter(since))
                .mapToInt(UserSanctionEntity::getPoints).sum();
        SanctionPolicy policy = SanctionPolicy.of(total);
        boolean decided = target.getType() == SanctionTypeCode.SUSPENSION && policy.type() == SanctionTypeCode.PERMANENT_REVIEW;
        target.recalculate(total, decided ? SanctionTypeCode.SUSPENSION : policy.type(), policy.endsAt(target.getStartedAt()));
    }

    private static void restore(UserEntity user, List<UserSanctionEntity> remaining, LocalDateTime now) {
        remaining.stream()
                .filter(other -> other.getEndsAt() != null && other.getEndsAt().isAfter(now))
                .max(Comparator.comparing(UserSanctionEntity::getEndsAt))
                .ifPresentOrElse(
                        other -> user.suspendUntil(other.getViolationCode().getDesc(), other.getStartedAt(), other.getEndsAt()),
                        user::resume);
    }

    /** 영구 정지 검토 중인 제재를 최고관리자가 결정한다 */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public SanctionDto.SanctionResponse decidePermanent(UserInfo operator, Long sanctionId, boolean permanent) {
        AdminPermissions.requireSuperAdmin(operator);
        UserEntity user = lockOwner(sanctionId);
        UserSanctionEntity sanction = find(sanctionId);
        if (sanction.isCancelled() || sanction.getType() != SanctionTypeCode.PERMANENT_REVIEW) {
            throw new ConflictException(AuthErrorCode.SANCTION_NOT_CHANGEABLE);
        }
        String before = sanction.getType().getDesc();
        if (permanent) {
            LocalDateTime now = LocalDateTime.now(clock);
            sanction.makePermanent(now);
            if (user.getStatus() != UserStatusCode.WITHDRAWN) {
                user.suspend("영구 정지: " + sanction.getViolationCode().getDesc(), now);
                publishStatus(user);
                tokenService.logoutAll(user.getUuid());
            }
        } else {
            sanction.keepSuspension();
        }
        AdminActivityContext.change("제재", before, sanction.getType().getDesc());
        return getSanction(sanctionId);
    }

    /** 영구 정지한 회원은 최고관리자만 풀 수 있다 */
    @Transactional(readOnly = true)
    public void checkResumable(UserInfo operator, String userUuid) {
        if (userSanctionRepository.existsActive(userUuid, SanctionTypeCode.PERMANENT)) {
            AdminPermissions.requireSuperAdmin(operator);
        }
    }

    private void publishStatus(UserEntity user) {
        eventPublisher.publishEvent(new AccountEvent.StatusChanged(user.getId(), user.getStatus(), user.getWithdrawnAt()));
    }

    private UserEntity lockOwner(Long sanctionId) {
        return lock(userSanctionRepository.findUserId(sanctionId).orElseThrow(() -> notFound(sanctionId)));
    }

    private UserEntity lock(Long userId) {
        return userRepository.findForUpdate(userId).orElseThrow(UserNotFoundException::new);
    }

    private UserSanctionEntity find(Long sanctionId) {
        return userSanctionRepository.findById(sanctionId).orElseThrow(() -> notFound(sanctionId));
    }

    private SanctionDto.SanctionResponse getSanction(Long sanctionId) {
        userSanctionRepository.flush(); // 조회에 바꾼 내용이 보이게 한다
        return userSanctionRepository.findRow(sanctionId).map(SanctionDto.SanctionResponse::from).orElseThrow(() -> notFound(sanctionId));
    }

    private static RuntimeException notFound(Long sanctionId) {
        return new NotFoundException(AuthErrorCode.SANCTION_NOT_FOUND).messageArgs(sanctionId);
    }
}
