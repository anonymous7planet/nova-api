package com.nova.anonymousplanet.auth.member.repository;

import com.nova.anonymousplanet.auth.member.constant.ReportStatusCode;
import com.nova.anonymousplanet.auth.member.constant.SanctionTypeCode;
import com.nova.anonymousplanet.auth.member.entity.UserReportEntity;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.repository
 * fileName : ReportEvidenceRepository
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 보관 기간이 지난 신고 증거 찾기와 지우기
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
public interface ReportEvidenceRepository extends Repository<UserReportEntity, Long> {

    /**
     * 처리가 끝나고 기간이 지난 신고. 기각한 신고는 기간만 본다.
     * 확정한 신고는 신고당한 회원에게 유효한 제재(점수가 살아 있거나 영구 정지·영구 정지 검토)가 하나라도 있으면 남긴다.
     * 제재는 여러 신고의 점수를 더해 정하므로, 그 신고로 받은 제재만 보면 근거의 일부가 먼저 사라진다
     */
    String EXPIRED = """
             r.evidencePurgedAt is null
              and ((r.status = :rejected and r.handledAt < :before)
                or (r.status = :accepted and coalesce(r.confirmedAt, r.handledAt) < :before
                    and not exists (select 1 from UserSanctionEntity s
                                    where s.userId = r.reportedUserId and s.cancelledAt is null
                                      and (s.type in :permanentTypes or s.startedAt > :pointsSince))))
            """;

    @Query("select r.id from UserReportEntity r where r.id > :afterId and " + EXPIRED + " order by r.id")
    List<Long> findTargets(@Param("afterId") Long afterId, @Param("before") LocalDateTime before, @Param("pointsSince") LocalDateTime pointsSince,
                           @Param("rejected") ReportStatusCode rejected, @Param("accepted") ReportStatusCode accepted,
                           @Param("permanentTypes") Collection<SanctionTypeCode> permanentTypes, Limit limit);

    @Query("select count(r) > 0 from UserReportEntity r where r.id = :reportId and " + EXPIRED)
    boolean isExpired(@Param("reportId") Long reportId, @Param("before") LocalDateTime before, @Param("pointsSince") LocalDateTime pointsSince,
                      @Param("rejected") ReportStatusCode rejected, @Param("accepted") ReportStatusCode accepted,
                      @Param("permanentTypes") Collection<SanctionTypeCode> permanentTypes);

    @Query("select f.storageKey from UserReportFileEntity f where f.reportId = :reportId")
    List<String> findFileKeys(@Param("reportId") Long reportId);

    /** 신고에 복사한 대화의 사진 파일. 채팅방이나 다른 신고가 함께 쓰는 파일은 뺀다 */
    @Query("""
            select distinct m.imageKey from UserReportMessageEntity m
            where m.reportId = :reportId and m.imageKey is not null
              and not exists (select 1 from ChatMessageEntity c where c.imageKey = m.imageKey)
              and not exists (select 1 from UserReportMessageEntity o where o.imageKey = m.imageKey and o.reportId <> :reportId)
            """)
    List<String> findUnsharedImageKeys(@Param("reportId") Long reportId);

    @Modifying
    @Query("delete from UserReportFileEntity f where f.reportId = :reportId")
    void deleteFiles(@Param("reportId") Long reportId);

    @Modifying
    @Query("delete from UserReportMessageEntity m where m.reportId = :reportId")
    void deleteMessages(@Param("reportId") Long reportId);
}
