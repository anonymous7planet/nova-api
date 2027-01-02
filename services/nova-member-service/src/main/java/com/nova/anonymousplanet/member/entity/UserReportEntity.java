package com.nova.anonymousplanet.member.entity;

import com.nova.anonymousplanet.member.constant.ReportSourceCode;
import com.nova.anonymousplanet.member.constant.ReportReasonCode;
import com.nova.anonymousplanet.member.constant.ReportStatusCode;
import com.nova.anonymousplanet.persistence.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.entity
 * fileName : UserReportEntity
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 회원 신고
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
@Entity
@Table(name = "tb_user_report", indexes = {
        @Index(name = "idx_user_report_status", columnList = "status_code"),
        @Index(name = "idx_user_report_reported", columnList = "reported_user_id")
})
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UserReportEntity extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "report_id")
    private Long id;

    @Column(name = "reporter_user_id", nullable = false, updatable = false, comment = "신고한 회원 ID")
    private Long reporterUserId;

    @Column(name = "reported_user_id", nullable = false, updatable = false, comment = "신고당한 회원 ID")
    private Long reportedUserId;

    @Column(name = "reason_code", nullable = false, updatable = false, length = 20, comment = "신고 사유")
    private ReportReasonCode reasonCode;

    @Column(name = "description", length = 1000, comment = "신고 내용")
    private String description;

    @Column(name = "status_code", nullable = false, length = 20, comment = "처리 상태 (RECEIVED, REVIEWED, ACCEPTED, REJECTED)")
    private ReportStatusCode status;

    /** 처리 전에만 "신고한 회원:신고당한 회원"이 들어 있다. 겹칠 수 없어서 동시에 신고해도 한 건만 저장된다 */
    @Column(name = "open_key", unique = true, length = 50, comment = "처리 전 중복 신고 방지 (처리하면 NULL)")
    private String openKey;

    @Column(name = "handled_memo", length = 1000, comment = "1차 검토의 판단 근거")
    private String handledMemo;

    @Column(name = "handled_by", comment = "1차 검토한 관리자 ID")
    private Long handledBy;

    @Column(name = "handled_at", comment = "처리 일시")
    private LocalDateTime handledAt;

    /** 신고한 회원이 고른 사유와 다를 수 있다 */
    @Column(name = "violation_code", length = 20, comment = "1차 검토에서 정한 위반 항목")
    private ReportReasonCode violationCode;

    @Column(name = "violation_points", comment = "위반 점수 (같은 사건이면 0)")
    private Integer violationPoints;

    @Column(name = "same_incident_report_id", comment = "같은 사건으로 먼저 확정한 신고 번호")
    private Long sameIncidentReportId;

    @Column(name = "confirmed_memo", length = 1000, comment = "2차 확인 의견 (돌려보낸 이유 포함)")
    private String confirmedMemo;

    @Column(name = "confirmed_by", comment = "2차 확인한 관리자 ID")
    private Long confirmedBy;

    @Column(name = "confirmed_at", comment = "2차 확인 일시")
    private LocalDateTime confirmedAt;

    @Column(name = "evidence_purged_at", comment = "신고 내용과 증거를 지운 일시 (보관 기간이 지남)")
    private LocalDateTime evidencePurgedAt;

    /** 두 사람이 이어진 곳으로 접수할 때 정하고, 틀렸으면 1차 검토에서 고친다 */
    @Column(name = "source_code", nullable = false, length = 10, comment = "신고 출처 (FRIEND, DATE, MATCH)")
    private ReportSourceCode source = ReportSourceCode.FRIEND;

    public void changeSource(ReportSourceCode source) {
        this.source = source;
    }

    public static UserReportEntity create(Long reporterUserId, Long reportedUserId, ReportReasonCode reasonCode, String description) {
        UserReportEntity report = new UserReportEntity();
        report.reporterUserId = reporterUserId;
        report.reportedUserId = reportedUserId;
        report.reasonCode = reasonCode;
        report.description = description;
        report.status = ReportStatusCode.RECEIVED;
        report.openKey = openKey(reporterUserId, reportedUserId);
        return report;
    }

    public static String openKey(Long reporterUserId, Long reportedUserId) {
        return reporterUserId + ":" + reportedUserId;
    }

    public boolean isClosed() {
        return status == ReportStatusCode.ACCEPTED || status == ReportStatusCode.REJECTED;
    }

    /** 1차 검토: 위반이 맞다고 보고 2차 확인으로 넘긴다 */
    public void review(ReportReasonCode violationCode, int points, Long sameIncidentReportId, String memo, Long operatorId, LocalDateTime now) {
        this.status = ReportStatusCode.REVIEWED;
        this.violationCode = violationCode;
        this.violationPoints = points;
        this.sameIncidentReportId = sameIncidentReportId;
        recordReview(memo, operatorId, now);
    }

    /** 1차 검토: 기각하고 끝낸다. 같은 회원을 다시 신고할 수 있다 */
    public void reject(String memo, Long operatorId, LocalDateTime now) {
        this.status = ReportStatusCode.REJECTED;
        this.openKey = null;
        this.violationCode = null;
        this.violationPoints = null;
        this.sameIncidentReportId = null;
        recordReview(memo, operatorId, now);
    }

    private void recordReview(String memo, Long operatorId, LocalDateTime now) {
        this.handledMemo = memo;
        this.handledBy = operatorId;
        this.handledAt = now;
        this.confirmedMemo = null;
        this.confirmedBy = null;
        this.confirmedAt = null;
    }

    /** 보관 기간이 지나 신고 내용을 지운다. 누가 누구를 신고했는지와 처리 결과는 남긴다 (서로 다시 소개하지 않는 데 쓴다) */
    public void purgeEvidence(LocalDateTime now) {
        this.description = null;
        this.evidencePurgedAt = now;
    }

    /** 2차 확인: 확정하거나, 1차 검토를 다시 하도록 돌려보낸다 */
    public void confirm(boolean approved, String memo, Long operatorId, LocalDateTime now) {
        this.status = approved ? ReportStatusCode.ACCEPTED : ReportStatusCode.RECEIVED;
        if (approved) {
            this.openKey = null;
        }
        this.confirmedMemo = memo;
        this.confirmedBy = operatorId;
        this.confirmedAt = now;
    }
}
