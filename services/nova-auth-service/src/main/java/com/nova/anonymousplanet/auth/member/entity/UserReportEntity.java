package com.nova.anonymousplanet.auth.member.entity;

import com.nova.anonymousplanet.auth.member.constant.ReportReasonCode;
import com.nova.anonymousplanet.auth.member.constant.ReportStatusCode;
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
 * packageName : com.nova.anonymousplanet.auth.member.entity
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

    @Column(name = "description", updatable = false, length = 1000, comment = "신고 내용")
    private String description;

    @Column(name = "status_code", nullable = false, length = 20, comment = "처리 상태 (RECEIVED, ACCEPTED, REJECTED)")
    private ReportStatusCode status;

    /** 처리 전에만 "신고한 회원:신고당한 회원"이 들어 있다. 겹칠 수 없어서 동시에 신고해도 한 건만 저장된다 */
    @Column(name = "open_key", unique = true, length = 50, comment = "처리 전 중복 신고 방지 (처리하면 NULL)")
    private String openKey;

    @Column(name = "handled_memo", length = 200, comment = "처리 메모")
    private String handledMemo;

    @Column(name = "handled_by", comment = "처리한 관리자 ID")
    private Long handledBy;

    @Column(name = "handled_at", comment = "처리 일시")
    private LocalDateTime handledAt;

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

    public boolean isHandled() {
        return status != ReportStatusCode.RECEIVED;
    }

    /** 처리하면 같은 회원을 다시 신고할 수 있다 */
    public void handle(boolean accepted, String memo, Long handledBy, LocalDateTime handledAt) {
        this.status = accepted ? ReportStatusCode.ACCEPTED : ReportStatusCode.REJECTED;
        this.openKey = null;
        this.handledMemo = memo;
        this.handledBy = handledBy;
        this.handledAt = handledAt;
    }
}
