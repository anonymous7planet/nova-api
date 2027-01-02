package com.nova.anonymousplanet.member.entity;

import com.nova.anonymousplanet.core.constant.YesNoCode;
import com.nova.anonymousplanet.member.constant.ReportReasonCode;
import com.nova.anonymousplanet.member.constant.SanctionTypeCode;
import com.nova.anonymousplanet.persistence.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.entity
 * fileName : UserSanctionEntity
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 신고가 확정되어 받은 제재. 취소해도 지우지 않고 점수만 세지 않는다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
@Entity
@Table(name = "tb_user_sanction", indexes = @Index(name = "idx_user_sanction_user", columnList = "user_id, started_at"))
@Getter
@Builder
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UserSanctionEntity extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "sanction_id")
    private Long id;

    @Column(name = "user_id", nullable = false, updatable = false, comment = "제재받은 회원 ID")
    private Long userId;

    @Column(name = "report_id", nullable = false, updatable = false, unique = true, comment = "근거가 된 신고 번호")
    private Long reportId;

    @Column(name = "violation_code", nullable = false, updatable = false, length = 20, comment = "위반 항목")
    private ReportReasonCode violationCode;

    @Column(name = "points", nullable = false, updatable = false, comment = "위반 점수")
    private Integer points;

    @Column(name = "total_points", nullable = false, comment = "이 제재까지 더한 최근 2년 점수")
    private Integer totalPoints;

    @Column(name = "type_code", nullable = false, length = 20, comment = "제재 종류 (WARNING, SUSPENSION, PERMANENT_REVIEW, PERMANENT)")
    private SanctionTypeCode type;

    @Column(name = "started_at", nullable = false, updatable = false, comment = "제재 시작 일시")
    private LocalDateTime startedAt;

    @Column(name = "ends_at", comment = "정지 종료 일시 (경고·영구 정지는 NULL)")
    private LocalDateTime endsAt;

    @Column(name = "permanent_at", comment = "영구 정지 결정 일시")
    private LocalDateTime permanentAt;

    @Column(name = "cancelled_at", comment = "제재 취소 일시")
    private LocalDateTime cancelledAt;

    @Column(name = "cancelled_by", comment = "제재를 취소한 관리자 ID")
    private Long cancelledBy;

    @Column(name = "cancel_reason", length = 200, comment = "제재 취소 사유")
    private String cancelReason;

    /** 심각한 위반이라 점수와 관계없이 바로 정지한 제재 */
    @Builder.Default
    @Column(name = "serious_yn", nullable = false, updatable = false, length = 1, comment = "심각한 위반 여부")
    private YesNoCode serious = YesNoCode.NO;

    /** 심각한 위반으로 정지한 채 최고관리자의 결정을 기다리는 중인지 */
    public boolean isSeriousPending() {
        return serious == YesNoCode.YES && type == SanctionTypeCode.PERMANENT_REVIEW && cancelledAt == null;
    }

    /** 심각한 위반이 아니라서 영구 정지하지 않는다. 점수에 맞는 정지로 바꾼다 */
    public void dismissSerious(SanctionTypeCode type, LocalDateTime endsAt) {
        this.type = type;
        this.endsAt = endsAt;
    }

    public boolean isCancelled() {
        return cancelledAt != null;
    }

    /** 앞선 제재가 취소되어 합계가 줄었을 때 다시 맞춘다 */
    public void recalculate(int totalPoints, SanctionTypeCode type, LocalDateTime endsAt) {
        this.totalPoints = totalPoints;
        this.type = type;
        this.endsAt = endsAt;
    }

    public void makePermanent(LocalDateTime now) {
        this.type = SanctionTypeCode.PERMANENT;
        this.permanentAt = now;
        this.endsAt = null;
    }

    /** 영구 정지하지 않기로 했다. 정해진 기간의 정지는 그대로다 */
    public void keepSuspension() {
        this.type = SanctionTypeCode.SUSPENSION;
    }

    public void cancel(Long operatorId, String reason, LocalDateTime now) {
        this.cancelledBy = operatorId;
        this.cancelReason = reason;
        this.cancelledAt = now;
    }
}
