package com.nova.anonymousplanet.member.entity;

import com.nova.anonymousplanet.core.exception.category.ConflictException;
import com.nova.anonymousplanet.member.constant.AppealStatusCode;
import com.nova.anonymousplanet.member.constant.ApplicationStageCode;
import com.nova.anonymousplanet.member.constant.ApplicationStatusCode;
import com.nova.anonymousplanet.member.constant.RejectCategoryCode;
import com.nova.anonymousplanet.member.constant.RejectTypeCode;
import com.nova.anonymousplanet.member.exception.MemberErrorCode;
import com.nova.anonymousplanet.persistence.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 승인 신청 한 건 (#199). 심사 규칙(F-03)은 여기에 둔다. 누가 어떤 등급인지는 서비스가 먼저 확인한다
 */
@Getter
@Entity
@Table(name = "tb_member_application")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MemberApplicationEntity extends BaseEntity {

    /** 30일 반려 뒤 다시 신청할 수 있을 때까지 */
    public static final int REAPPLY_DAYS = 30;
    /** 영구 반려 이의를 낼 수 있는 기간 */
    public static final int APPEAL_DAYS = 30;
    /** 심사를 연 채 두면 이 시간 뒤에는 다른 관리자가 이어받는다 */
    public static final Duration LOCK_TIME = Duration.ofMinutes(30);

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "application_id")
    private Long id;

    @Column(name = "user_id", nullable = false, updatable = false)
    private Long userId;

    @Column(name = "stage_code", nullable = false, updatable = false, length = 20)
    private ApplicationStageCode stage;

    @Column(name = "attempt_no", nullable = false, updatable = false)
    private int attemptNo;

    @Column(name = "status_code", nullable = false, length = 20)
    private ApplicationStatusCode status;

    @Column(name = "open_key", length = 50)
    private String openKey;

    @Column(name = "reject_type_code", length = 20)
    private RejectTypeCode rejectType;

    @Column(name = "reason", length = 200)
    private String reason;

    @Column(name = "reject_category_code", length = 30)
    private RejectCategoryCode rejectCategory;

    @Column(name = "manager_opinion", length = 500)
    private String managerOpinion;

    @Column(name = "decision_note", length = 500)
    private String decisionNote;

    /** 반려할 때의 회원 정보 ({@code 항목=해시;...}). 다음 신청에서 바뀐 항목을 찾는다 */
    @Column(name = "item_hashes", length = 1000)
    private String itemHashes;

    /** 반려할 때의 사진 파일. 다음 심사에서 이전 사진을 보여 주고, 승인되면 지운다 */
    @Column(name = "photo_keys", length = 2000)
    private String photoKeys;

    @Column(name = "reapply_available_on")
    private LocalDate reapplyAvailableOn;

    /** 지금 심사 화면을 연 사람. 30분 동안 다른 사람은 보기만 한다 */
    @Column(name = "viewer_id")
    private Long viewerId;

    @Column(name = "viewed_at")
    private LocalDateTime viewedAt;

    /** 담당자. 담당자와 최고관리자만 처리한다. 없으면 null */
    @Column(name = "assignee_id")
    private Long assigneeId;

    @Column(name = "assigned_at")
    private LocalDateTime assignedAt;

    @Column(name = "decided_by")
    private Long decidedBy;

    @Column(name = "decided_at")
    private LocalDateTime decidedAt;

    @Column(name = "appeal_content", length = 1000)
    private String appealContent;

    @Column(name = "appealed_at")
    private LocalDateTime appealedAt;

    @Column(name = "appeal_status_code", length = 20)
    private AppealStatusCode appealStatus;

    @Column(name = "appeal_decided_by")
    private Long appealDecidedBy;

    @Column(name = "appeal_decided_at")
    private LocalDateTime appealDecidedAt;

    /** @param previous 같은 단계의 마지막 신청. 처음이면 null */
    public static MemberApplicationEntity apply(Long userId, ApplicationStageCode stage, MemberApplicationEntity previous, LocalDate today) {
        if (previous != null) {
            previous.requireReapplicable(today);
        }
        MemberApplicationEntity application = new MemberApplicationEntity();
        application.userId = userId;
        application.stage = stage;
        application.attemptNo = previous == null ? 1 : previous.attemptNo + 1;
        application.changeStatus(ApplicationStatusCode.WAITING);
        return application;
    }

    private void requireReapplicable(LocalDate today) {
        if (isOpen()) {
            throw new ConflictException(MemberErrorCode.APPLICATION_OPEN_EXISTS);
        }
        if (status == ApplicationStatusCode.REJECTED && (rejectType == RejectTypeCode.PERMANENT
                || rejectType == RejectTypeCode.DAYS30 && today.isBefore(reapplyAvailableOn))) {
            throw new ConflictException(MemberErrorCode.APPLICATION_REAPPLY_BLOCKED);
        }
    }

    public boolean isOpen() {
        return status == ApplicationStatusCode.WAITING || status == ApplicationStatusCode.ESCALATED;
    }

    /** 회원에게 보여 줄 상태. 관리자에게 올린 반려는 결정 전까지 심사 중이다 */
    public ApplicationStatusCode getVisibleStatus() {
        return status == ApplicationStatusCode.ESCALATED ? ApplicationStatusCode.WAITING : status;
    }

    public void assign(Long assigneeId, LocalDateTime now) {
        this.assigneeId = assigneeId;
        this.assignedAt = assigneeId == null ? null : now;
        release(); // 앞 담당자가 열어 둔 잠금을 푼다
    }

    /** 심사를 연다. 다른 관리자가 보고 있으면 false (보기만 할 수 있다) */
    public boolean view(Long operatorId, LocalDateTime now) {
        if (isLockedBy(operatorId, now)) {
            return false;
        }
        this.viewerId = operatorId;
        this.viewedAt = now;
        return true;
    }

    private boolean isLockedBy(Long operatorId, LocalDateTime now) {
        return viewerId != null && !viewerId.equals(operatorId) && viewedAt.plus(LOCK_TIME).isAfter(now);
    }

    /** 지금 누군가 심사 화면을 열어 보고 있는지 */
    public boolean isInReview(LocalDateTime now) {
        return isOpen() && viewerId != null && viewedAt.plus(LOCK_TIME).isAfter(now);
    }

    public void approve(Long operatorId, LocalDateTime now) {
        requireProcessable(operatorId, now);
        finish(ApplicationStatusCode.APPROVED, operatorId, now);
        this.rejectType = null;
        this.reason = null;
        this.rejectCategory = null;
    }

    public void reject(RejectTypeCode type, String reason, Long operatorId, LocalDateTime now) {
        requireProcessable(operatorId, now);
        this.rejectType = type;
        this.reason = reason;
        this.reapplyAvailableOn = type == RejectTypeCode.DAYS30 ? now.toLocalDate().plusDays(REAPPLY_DAYS) : null;
        finish(ApplicationStatusCode.REJECTED, operatorId, now);
    }

    public void categorize(RejectCategoryCode category) {
        this.rejectCategory = category;
    }

    public void keepPhotos(java.util.List<String> keys) {
        this.photoKeys = keys == null || keys.isEmpty() ? null : String.join("\n", keys);
    }

    public java.util.List<String> keptPhotos() {
        return photoKeys == null ? java.util.List.of() : java.util.List.of(photoKeys.split("\n"));
    }

    public void keepItemHashes(String itemHashes) {
        this.itemHashes = itemHashes;
    }

    /** 바로 재신청으로 반려한 신청의 사유를 새로 적는다 */
    public void rewriteReason(String reason, Long operatorId, LocalDateTime now) {
        if (status != ApplicationStatusCode.REJECTED || rejectType != RejectTypeCode.RETRY) {
            throw new ConflictException(MemberErrorCode.APPLICATION_CLOSED);
        }
        this.reason = reason;
        this.decidedBy = operatorId;
        this.decidedAt = now;
    }

    /** 매니저가 30일·영구 반려를 관리자에게 올린다 */
    public void escalate(RejectTypeCode type, String reason, String opinion, Long operatorId, LocalDateTime now) {
        requireProcessable(operatorId, now);
        this.rejectType = type;
        this.reason = reason;
        this.managerOpinion = opinion;
        changeStatus(ApplicationStatusCode.ESCALATED);
        release();
    }

    /** 관리자가 매니저에게 돌려보낸다 */
    public void returnToManager(String note, Long operatorId, LocalDateTime now) {
        requireProcessable(operatorId, now);
        this.decisionNote = note;
        changeStatus(ApplicationStatusCode.WAITING);
        release();
    }

    public void keepNote(String note) {
        this.decisionNote = note;
    }

    public void cancel() {
        if (!isOpen()) {
            throw new ConflictException(MemberErrorCode.APPLICATION_CLOSED);
        }
        changeStatus(ApplicationStatusCode.CANCELLED);
        release();
    }

    public void appeal(String content, LocalDateTime now) {
        if (status != ApplicationStatusCode.REJECTED || rejectType != RejectTypeCode.PERMANENT
                || appealStatus != null || decidedAt.plusDays(APPEAL_DAYS).isBefore(now)) {
            throw new ConflictException(MemberErrorCode.APPEAL_NOT_ALLOWED);
        }
        this.appealContent = content;
        this.appealedAt = now;
        this.appealStatus = AppealStatusCode.WAITING;
    }

    /**
     * @param otherAdminExists 처음 결정한 사람 말고 관리자가 더 있는지. 없으면 최고관리자가 자기 결정을 다시 볼 수 있다
     */
    public void decideAppeal(boolean accept, Long operatorId, boolean otherAdminExists, LocalDateTime now) {
        if (appealStatus != AppealStatusCode.WAITING) {
            throw new ConflictException(MemberErrorCode.APPLICATION_CLOSED);
        }
        if (operatorId.equals(decidedBy) && otherAdminExists) {
            throw new ConflictException(MemberErrorCode.APPEAL_SAME_DECIDER);
        }
        this.appealStatus = accept ? AppealStatusCode.ACCEPTED : AppealStatusCode.DECLINED;
        this.appealDecidedBy = operatorId;
        this.appealDecidedAt = now;
        if (accept) {
            this.status = ApplicationStatusCode.APPROVED;
        }
    }

    private void requireProcessable(Long operatorId, LocalDateTime now) {
        if (!isOpen()) {
            throw new ConflictException(MemberErrorCode.APPLICATION_CLOSED);
        }
        if (isLockedBy(operatorId, now)) {
            throw new ConflictException(MemberErrorCode.APPLICATION_LOCKED);
        }
    }

    private void finish(ApplicationStatusCode result, Long operatorId, LocalDateTime now) {
        this.decidedBy = operatorId;
        this.decidedAt = now;
        changeStatus(result);
        release();
    }

    private void changeStatus(ApplicationStatusCode next) {
        this.status = next;
        this.openKey = isOpen() ? userId + ":" + stage.getCode() : null;
    }

    private void release() {
        this.viewerId = null;
        this.viewedAt = null;
    }
}
