package com.nova.anonymousplanet.auth.member.service;

import java.util.Map;
import com.nova.anonymousplanet.auth.service.MemberAccountService;
import com.nova.anonymousplanet.auth.dto.v1.MemberAccountDto;
import com.nova.anonymousplanet.auth.member.constant.NotificationTypeCode;
import com.nova.anonymousplanet.auth.exception.AuthErrorCode;
import com.nova.anonymousplanet.auth.member.constant.SanctionTypeCode;
import com.nova.anonymousplanet.auth.member.dto.v1.SanctionDto;
import com.nova.anonymousplanet.auth.member.entity.UserReportEntity;
import com.nova.anonymousplanet.auth.member.entity.UserSanctionEntity;
import com.nova.anonymousplanet.auth.member.repository.UserSanctionRepository;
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
    private final MemberAccountService memberAccountService;
    private final NotificationService notificationService;
    private final Clock clock;

    /**
     * 확정된 신고 1건의 제재를 적용한다. 신고를 확정하는 트랜잭션(READ_COMMITTED) 안에서 부른다.
     * 회원을 먼저 잠가, 같은 회원의 신고를 동시에 확정해도 점수가 빠지지 않게 한다.
     */
    @Transactional
    public void apply(UserReportEntity report) {
        MemberAccountDto.State user = memberAccountService.lock(report.getReportedUserId());
        LocalDateTime now = LocalDateTime.now(clock);
        int total = Math.toIntExact(currentPoints(user.userId()) + report.getViolationPoints());
        SanctionPolicy policy = SanctionPolicy.of(total);
        LocalDateTime endsAt = policy.endsAt(now);
        UserSanctionEntity sanction = userSanctionRepository.save(UserSanctionEntity.builder()
                .userId(user.userId()).reportId(report.getId())
                .violationCode(report.getViolationCode()).points(report.getViolationPoints()).totalPoints(total)
                .type(policy.type()).startedAt(now).endsAt(endsAt)
                .build());
        notificationService.notify(user.userId(), NotificationTypeCode.SANCTIONED, null, null, sanction.getId());
        AdminActivityContext.change("위반 점수", String.valueOf(total - report.getViolationPoints()), String.valueOf(total));
        if (endsAt != null && canExtend(user, endsAt)) {
            memberAccountService.suspend(user.userId(), report.getViolationCode().getDesc(), now, endsAt);
            memberAccountService.logoutAll(user.userUuid());
        }
        log.info("회원 제재 userUuid={}, reportId={}, type={}, totalPoints={}", user.userUuid(), report.getId(), policy.type(), total);
    }

    /** 탈퇴한 회원은 두고, 기간이 없거나 더 긴 정지를 짧게 바꾸지 않는다 */
    private static boolean canExtend(MemberAccountDto.State user, LocalDateTime endsAt) {
        if (user.status() == UserStatusCode.SUSPENDED) {
            return user.suspendedUntil() != null && user.suspendedUntil().isBefore(endsAt);
        }
        return user.status() != UserStatusCode.WITHDRAWN;
    }

    /** 최근 2년 점수 합계 */
    @Transactional(readOnly = true)
    public long currentPoints(Long userId) {
        return userSanctionRepository.sumPoints(userId, LocalDateTime.now(clock).minusYears(SanctionPolicy.POINT_YEARS));
    }

    @Transactional(readOnly = true)
    public NovaPagingResponse<SanctionDto.SanctionResponse> getSanctions(String userUuid, SanctionTypeCode type, int page, int size) {
        var rows = userSanctionRepository.search(userUuid, type, PageRequest.of(page, size));
        Map<Long, String> loginIds = memberAccountService.getLoginIds(rows.stream().map(UserSanctionRepository.Row::cancelledBy).toList());
        return NovaPagingUtils.from(rows, row -> SanctionDto.SanctionResponse.from(row, row.cancelledBy() == null ? null : loginIds.get(row.cancelledBy())));
    }

    /** 신고로 받은 제재. 없으면 null */
    @Transactional(readOnly = true)
    public SanctionDto.SanctionResponse findByReport(Long reportId) {
        return userSanctionRepository.findRowByReportId(reportId).map(this::toResponse).orElse(null);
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
        MemberAccountDto.State user = lockOwner(sanctionId);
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
        notificationService.withdraw(user.userId(), NotificationTypeCode.SANCTIONED, sanctionId);

        List<UserSanctionEntity> remaining = userSanctionRepository.findByUserIdAndCancelledAtIsNullOrderByIdAsc(user.userId()).stream()
                .filter(other -> !other.isCancelled()).toList();
        remaining.stream().filter(other -> other.getId() > sanctionId).forEach(other -> recalculate(other, remaining));

        // 기간이 없는 정지는 이 영구 정지로 생긴 것만 되돌린다 (관리자가 따로 건 정지는 그대로)
        boolean bySanction = user.suspendedUntil() != null || (permanent && Objects.equals(user.suspendedAt(), sanction.getPermanentAt()));
        if (user.status() == UserStatusCode.SUSPENDED && bySanction) {
            restore(user.userId(), remaining, now);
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

    private void restore(Long userId, List<UserSanctionEntity> remaining, LocalDateTime now) {
        remaining.stream()
                .filter(other -> other.getEndsAt() != null && other.getEndsAt().isAfter(now))
                .max(Comparator.comparing(UserSanctionEntity::getEndsAt))
                .ifPresentOrElse(
                        other -> memberAccountService.suspend(userId, other.getViolationCode().getDesc(), other.getStartedAt(), other.getEndsAt()),
                        () -> memberAccountService.resume(userId));
    }

    /** 영구 정지 검토 중인 제재를 최고관리자가 결정한다 */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public SanctionDto.SanctionResponse decidePermanent(UserInfo operator, Long sanctionId, boolean permanent) {
        AdminPermissions.requireSuperAdmin(operator);
        MemberAccountDto.State user = lockOwner(sanctionId);
        UserSanctionEntity sanction = find(sanctionId);
        if (sanction.isCancelled() || sanction.getType() != SanctionTypeCode.PERMANENT_REVIEW) {
            throw new ConflictException(AuthErrorCode.SANCTION_NOT_CHANGEABLE);
        }
        String before = sanction.getType().getDesc();
        if (permanent) {
            LocalDateTime now = LocalDateTime.now(clock);
            sanction.makePermanent(now);
            if (user.status() != UserStatusCode.WITHDRAWN) {
                memberAccountService.suspend(user.userId(), "영구 정지: " + sanction.getViolationCode().getDesc(), now, null);
                memberAccountService.logoutAll(user.userUuid());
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

    private MemberAccountDto.State lockOwner(Long sanctionId) {
        return memberAccountService.lock(userSanctionRepository.findUserId(sanctionId).orElseThrow(() -> notFound(sanctionId)));
    }

    private UserSanctionEntity find(Long sanctionId) {
        return userSanctionRepository.findById(sanctionId).orElseThrow(() -> notFound(sanctionId));
    }

    private SanctionDto.SanctionResponse getSanction(Long sanctionId) {
        userSanctionRepository.flush(); // 조회에 바꾼 내용이 보이게 한다
        return userSanctionRepository.findRow(sanctionId).map(this::toResponse).orElseThrow(() -> notFound(sanctionId));
    }

    private SanctionDto.SanctionResponse toResponse(UserSanctionRepository.Row row) {
        return SanctionDto.SanctionResponse.from(row, memberAccountService.getLoginId(row.cancelledBy()));
    }

    private static RuntimeException notFound(Long sanctionId) {
        return new NotFoundException(AuthErrorCode.SANCTION_NOT_FOUND).messageArgs(sanctionId);
    }
}
