package com.nova.anonymousplanet.member.service;

import com.nova.anonymousplanet.core.constant.YesNoCode;
import com.nova.anonymousplanet.member.repository.UserProfileRepository;
import com.nova.anonymousplanet.client.account.AccountInternalDto;
import com.nova.anonymousplanet.client.account.AccountInternalClient;
import java.util.Map;
import com.nova.anonymousplanet.member.constant.NotificationTypeCode;
import com.nova.anonymousplanet.member.exception.MemberErrorCode;
import com.nova.anonymousplanet.member.constant.SanctionTypeCode;
import com.nova.anonymousplanet.member.dto.v1.SanctionDto;
import com.nova.anonymousplanet.member.entity.UserReportEntity;
import com.nova.anonymousplanet.member.entity.UserSanctionEntity;
import com.nova.anonymousplanet.member.repository.UserSanctionRepository;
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
 * packageName : com.nova.anonymousplanet.member.service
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

    private final MemberNameService memberNameService;
    private final UserSanctionRepository userSanctionRepository;
    private final AccountInternalClient accountClient;
    private final UserProfileRepository userProfileRepository;
    private final NotificationService notificationService;
    private final Clock clock;

    /**
     * 확정된 신고 1건의 제재를 적용한다. 신고를 확정하는 트랜잭션(READ_COMMITTED) 안에서 부른다.
     * 회원을 먼저 잠가, 같은 회원의 신고를 동시에 확정해도 점수가 빠지지 않게 한다.
     */
    @Transactional
    public void apply(UserReportEntity report) {
        apply(report, false);
    }

    /** @param serious 심각한 위반. 점수와 관계없이 바로 정지하고 최고관리자의 결정을 기다린다 */
    @Transactional
    public void apply(UserReportEntity report, boolean serious) {
        AccountInternalDto.State user = lockMember(report.getReportedUserId());
        LocalDateTime now = LocalDateTime.now(clock);
        int total = Math.toIntExact(currentPoints(user.userId()) + report.getViolationPoints());
        SanctionPolicy policy = SanctionPolicy.of(total);
        LocalDateTime endsAt = serious ? null : policy.endsAt(now);
        SanctionTypeCode type = serious ? SanctionTypeCode.PERMANENT_REVIEW : policy.type();
        UserSanctionEntity sanction = userSanctionRepository.save(UserSanctionEntity.builder()
                .userId(user.userId()).reportId(report.getId())
                .violationCode(report.getViolationCode()).points(report.getViolationPoints()).totalPoints(total)
                .type(type).startedAt(now).endsAt(endsAt).serious(serious ? YesNoCode.YES : YesNoCode.NO)
                .build());
        notificationService.notify(user.userId(), NotificationTypeCode.SANCTIONED, null, null, sanction.getId());
        AdminActivityContext.change("위반 점수", String.valueOf(total - report.getViolationPoints()), String.valueOf(total));
        boolean suspendNow = serious ? user.status() != UserStatusCode.WITHDRAWN
                && !(user.status() == UserStatusCode.SUSPENDED && user.suspendedUntil() == null)
                : endsAt != null && canExtend(user, endsAt);
        if (suspendNow) {
            userSanctionRepository.flush(); // 계정 변경 전에 제재 저장이 되는지 먼저 확인한다
            accountClient.suspend(user.userId(), new AccountInternalDto.SuspendRequest(report.getViolationCode().getDesc(), now, endsAt));
        }
        log.info("회원 제재 userUuid={}, reportId={}, type={}, totalPoints={}", user.userUuid(), report.getId(), type, total);
    }

    /** 탈퇴한 회원은 두고, 기간이 없거나 더 긴 정지를 짧게 바꾸지 않는다 */
    private static boolean canExtend(AccountInternalDto.State user, LocalDateTime endsAt) {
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
    public NovaPagingResponse<SanctionDto.SanctionResponse> getSanctions(String userUuid, SanctionTypeCode type, String nickname, String name, int page, int size) {
        MemberKeyword keyword = MemberKeyword.of(accountClient, nickname, name);
        var rows = userSanctionRepository.search(userUuid, type, keyword.nickname(), keyword.byName(), keyword.userIds(), PageRequest.of(page, size));
        Map<Long, String> loginIds = accountClient.getLoginIds(rows.stream().map(UserSanctionRepository.Row::cancelledBy).filter(Objects::nonNull).distinct().toList()).names();
        Map<String, String> names = memberNameService.masked(rows.getContent().stream().map(UserSanctionRepository.Row::userUuid).toList());
        return NovaPagingUtils.from(rows, row -> SanctionDto.SanctionResponse.from(row, row.cancelledBy() == null ? null : loginIds.get(row.cancelledBy()),
                names.get(row.userUuid())));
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
        AccountInternalDto.State user = lockOwner(sanctionId);
        UserSanctionEntity sanction = find(sanctionId);
        if (sanction.isCancelled()) {
            throw new ConflictException(MemberErrorCode.SANCTION_NOT_CHANGEABLE);
        }
        boolean permanent = sanction.getType() == SanctionTypeCode.PERMANENT;
        boolean seriousPending = sanction.isSeriousPending();
        if (permanent || seriousPending) {
            AdminPermissions.requireSuperAdmin(operator);
        }
        LocalDateTime now = LocalDateTime.now(clock);
        sanction.cancel(operator.userId(), reason.trim(), now);
        AdminActivityContext.change("제재", sanction.getType().getDesc(), "취소");
        notificationService.withdraw(user.userId(), NotificationTypeCode.SANCTIONED, sanctionId);

        List<UserSanctionEntity> remaining = userSanctionRepository.findByUserIdAndCancelledAtIsNullOrderByIdAsc(user.userId()).stream()
                .filter(other -> !other.isCancelled()).toList();
        remaining.stream().filter(other -> other.getId() > sanctionId).forEach(other -> recalculate(other, remaining));
        if (permanent) {
            accountClient.unblockSignup(user.userId());
        }

        // 기간이 없는 정지는 이 영구 정지로 생긴 것만 되돌린다 (관리자가 따로 건 정지는 그대로)
        boolean bySanction = user.suspendedUntil() != null || (permanent && Objects.equals(user.suspendedAt(), sanction.getPermanentAt()))
                || (seriousPending && Objects.equals(user.suspendedAt(), sanction.getStartedAt()));
        if (user.status() == UserStatusCode.SUSPENDED && bySanction) {
            userSanctionRepository.flush();
            restore(user.userId(), remaining, now);
        }
        return getSanction(sanctionId);
    }

    private static void recalculate(UserSanctionEntity target, List<UserSanctionEntity> remaining) {
        if (target.getType() == SanctionTypeCode.PERMANENT || target.isSeriousPending()) {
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
                        other -> accountClient.suspend(userId, new AccountInternalDto.SuspendRequest(
                                other.getViolationCode().getDesc(), other.getStartedAt(), other.getEndsAt())),
                        () -> accountClient.resume(userId));
    }

    /** 영구 정지 검토 중인 제재를 최고관리자가 결정한다 */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public SanctionDto.SanctionResponse decidePermanent(UserInfo operator, Long sanctionId, boolean permanent) {
        AdminPermissions.requireSuperAdmin(operator);
        AccountInternalDto.State user = lockOwner(sanctionId);
        UserSanctionEntity sanction = find(sanctionId);
        if (sanction.isCancelled() || sanction.getType() != SanctionTypeCode.PERMANENT_REVIEW) {
            throw new ConflictException(MemberErrorCode.SANCTION_NOT_CHANGEABLE);
        }
        String before = sanction.getType().getDesc();
        if (permanent) {
            LocalDateTime now = LocalDateTime.now(clock);
            sanction.makePermanent(now);
            accountClient.blockSignup(user.userId()); // 탈퇴하고 기다려도 다시 가입할 수 없다
            if (user.status() != UserStatusCode.WITHDRAWN) {
                userSanctionRepository.flush();
                accountClient.suspend(user.userId(), new AccountInternalDto.SuspendRequest("영구 정지: " + sanction.getViolationCode().getDesc(), now, null));
            }
        } else if (sanction.isSeriousPending()) {
            dismissSerious(user, sanction);
        } else {
            sanction.keepSuspension();
        }
        AdminActivityContext.change("제재", before, sanction.getType().getDesc());
        return getSanction(sanctionId);
    }

    /** 심각한 위반으로 건 기간 없는 정지를 풀고, 남은 제재가 있으면 그 기간으로 줄인다 */
    private void dismissSerious(AccountInternalDto.State user, UserSanctionEntity sanction) {
        LocalDateTime now = LocalDateTime.now(clock);
        boolean suspendedByThis = user.status() == UserStatusCode.SUSPENDED && user.suspendedUntil() == null
                && Objects.equals(user.suspendedAt(), sanction.getStartedAt());
        SanctionPolicy policy = SanctionPolicy.of(sanction.getTotalPoints());
        SanctionTypeCode type = policy.type() == SanctionTypeCode.PERMANENT_REVIEW ? SanctionTypeCode.SUSPENSION : policy.type();
        sanction.dismissSerious(type, policy.endsAt(sanction.getStartedAt()));
        if (suspendedByThis) {
            userSanctionRepository.flush();
            restore(user.userId(), userSanctionRepository.findByUserIdAndCancelledAtIsNullOrderByIdAsc(user.userId()), now);
        }
    }

    /** 영구 정지했거나 심각한 위반으로 결정을 기다리는 회원은 최고관리자만 풀 수 있다 */
    @Transactional(readOnly = true)
    public void checkResumable(UserInfo operator, String userUuid) {
        if (userSanctionRepository.existsActive(userUuid, SanctionTypeCode.PERMANENT) || userSanctionRepository.existsSeriousPending(userUuid)) {
            AdminPermissions.requireSuperAdmin(operator);
        }
    }

    private AccountInternalDto.State lockOwner(Long sanctionId) {
        return lockMember(userSanctionRepository.findUserId(sanctionId).orElseThrow(() -> notFound(sanctionId)));
    }

    /** 같은 회원의 제재를 동시에 처리하지 않도록 프로필 행을 먼저 잠근 뒤 계정 상태를 읽는다 */
    private AccountInternalDto.State lockMember(Long userId) {
        userProfileRepository.findForUpdate(userId);
        return accountClient.getState(userId);
    }

    private UserSanctionEntity find(Long sanctionId) {
        return userSanctionRepository.findById(sanctionId).orElseThrow(() -> notFound(sanctionId));
    }

    private SanctionDto.SanctionResponse getSanction(Long sanctionId) {
        userSanctionRepository.flush(); // 조회에 바꾼 내용이 보이게 한다
        return userSanctionRepository.findRow(sanctionId).map(this::toResponse).orElseThrow(() -> notFound(sanctionId));
    }

    private SanctionDto.SanctionResponse toResponse(UserSanctionRepository.Row row) {
        return SanctionDto.SanctionResponse.from(row, loginId(row.cancelledBy()),
                memberNameService.masked(java.util.Collections.singletonList(row.userUuid())).get(row.userUuid()));
    }

    private static RuntimeException notFound(Long sanctionId) {
        return new NotFoundException(MemberErrorCode.SANCTION_NOT_FOUND).messageArgs(sanctionId);
    }

    /** 번호가 null 이거나 아이디가 없으면 null */
    private String loginId(Long userId) {
        return userId == null ? null : accountClient.getLoginIds(List.of(userId)).names().get(userId);
    }
}
