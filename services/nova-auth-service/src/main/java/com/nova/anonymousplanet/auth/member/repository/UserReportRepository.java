package com.nova.anonymousplanet.auth.member.repository;

import com.nova.anonymousplanet.auth.member.constant.ReportReasonCode;
import com.nova.anonymousplanet.auth.member.constant.ReportStatusCode;
import com.nova.anonymousplanet.auth.member.dto.v1.ReportDto;
import com.nova.anonymousplanet.auth.member.dto.v1.SanctionDto;
import com.nova.anonymousplanet.auth.member.entity.UserReportEntity;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.repository
 * fileName : UserReportRepository
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 회원 신고 저장소
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
public interface UserReportRepository extends JpaRepository<UserReportEntity, Long> {

    String SELECT_ROW = """
            select new com.nova.anonymousplanet.auth.member.repository.UserReportRepository$Row(
                r.id, r.status, r.reasonCode, r.description, r.createdAt, r.handledAt, r.handledMemo, handler.loginId,
                reported.userUuid, reported.nickname, reported.accountStatus, reported.reportCount,
                reporter.userUuid, reporter.nickname, reporter.accountStatus, reporter.reportCount,
                r.reportedUserId, r.violationCode, r.violationPoints, r.sameIncidentReportId, r.confirmedMemo, confirmer.loginId, r.confirmedAt, r.evidencePurgedAt)
            from UserReportEntity r
            join UserProfileEntity reported on reported.id = r.reportedUserId
            join UserProfileEntity reporter on reporter.id = r.reporterUserId
            left join UserEntity handler on handler.id = r.handledBy
            left join UserEntity confirmer on confirmer.id = r.confirmedBy
            """;

    String CONDITION = """
            where (:status is null or r.status = :status)
              and (:reasonCode is null or r.reasonCode = :reasonCode)
              and (:reportedUserUuid is null or reported.userUuid = :reportedUserUuid)
            """;

    /** 관리자 목록. 나중에 접수한 것부터 */
    @Query(value = SELECT_ROW + CONDITION + " order by r.id desc",
            countQuery = "select count(r) from UserReportEntity r join UserProfileEntity reported on reported.id = r.reportedUserId " + CONDITION)
    Page<Row> search(@Param("status") ReportStatusCode status, @Param("reasonCode") ReportReasonCode reasonCode,
                     @Param("reportedUserUuid") String reportedUserUuid, Pageable pageable);

    @Query(SELECT_ROW + " where r.id = :reportId")
    Optional<Row> findRow(@Param("reportId") Long reportId);

    long countByStatus(ReportStatusCode status);

    boolean existsByOpenKey(String openKey);

    /** 처리용. 두 관리자가 동시에 처리하면 뒤에 온 쪽이 기다렸다가 이미 처리된 것을 보게 한다 */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from UserReportEntity r where r.id = :reportId")
    Optional<UserReportEntity> findForHandling(@Param("reportId") Long reportId);

    /** 신고 횟수를 1 올린다 (계정과 프로필의 사본). 동시에 신고해도 빠지지 않도록 DB 에서 바로 더한다 */
    default void increaseReportCount(Long userId) {
        increaseAccountReportCount(userId);
        increaseProfileReportCount(userId);
    }

    @Modifying
    @Query("update UserEntity u set u.reportCount = u.reportCount + 1 where u.id = :userId")
    void increaseAccountReportCount(@Param("userId") Long userId);

    @Modifying
    @Query("update UserProfileEntity p set p.reportCount = p.reportCount + 1 where p.id = :userId")
    void increaseProfileReportCount(@Param("userId") Long userId);

    /** 신고와 두 회원의 정보를 한 번에 읽은 것 */
    record Row(Long reportId, ReportStatusCode status, ReportReasonCode reasonCode, String description,
               LocalDateTime reportedAt, LocalDateTime handledAt, String handledMemo, String handledByLoginId,
               String reportedUuid, String reportedNickname, UserStatusCode reportedStatus, Integer reportedCount,
               String reporterUuid, String reporterNickname, UserStatusCode reporterStatus, Integer reporterCount,
               Long reportedUserId, ReportReasonCode violationCode, Integer violationPoints, Long sameIncidentReportId,
               String confirmedMemo, String confirmedByLoginId, LocalDateTime confirmedAt, LocalDateTime evidencePurgedAt) {

        public ReportDto.ReportSummary toSummary() {
            return new ReportDto.ReportSummary(reportId, status, reasonCode,
                    new ReportDto.Member(reportedUuid, reportedNickname, reportedStatus, reportedCount),
                    new ReportDto.Member(reporterUuid, reporterNickname, reporterStatus, reporterCount),
                    reportedAt, handledAt);
        }

        public ReportDto.ReportDetail toDetail(List<ReportDto.FileResponse> files, long chatMessageCount, long currentPoints, SanctionDto.SanctionResponse sanction) {
            return new ReportDto.ReportDetail(toSummary(), description, handledMemo, handledByLoginId, files, chatMessageCount,
                    violationCode, violationPoints, sameIncidentReportId, confirmedMemo, confirmedByLoginId, confirmedAt, currentPoints, sanction, evidencePurgedAt);
        }
    }
}
