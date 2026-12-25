package com.nova.anonymousplanet.auth.member.repository;

import com.nova.anonymousplanet.auth.member.constant.ReportReasonCode;
import com.nova.anonymousplanet.auth.member.constant.SanctionTypeCode;
import com.nova.anonymousplanet.auth.member.entity.UserSanctionEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.repository
 * fileName : UserSanctionRepository
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 회원 제재 저장소
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
public interface UserSanctionRepository extends JpaRepository<UserSanctionEntity, Long> {

    String SELECT_ROW = """
            select new com.nova.anonymousplanet.auth.member.repository.UserSanctionRepository$Row(
                s.id, u.uuid, p.nickname, s.reportId, s.violationCode, s.points, s.totalPoints, s.type,
                s.startedAt, s.endsAt, s.cancelledAt, s.cancelReason, canceller.loginId)
            from UserSanctionEntity s
            join UserEntity u on u.id = s.userId
            left join UserProfileEntity p on p.user.id = s.userId
            left join UserEntity canceller on canceller.id = s.cancelledBy
            """;
    String CONDITION = " where (:userUuid is null or u.uuid = :userUuid) and (:type is null or s.type = :type) ";

    /** 관리자 목록. 나중에 받은 것부터 (취소한 것도 나온다) */
    @Query(value = SELECT_ROW + CONDITION + " order by s.id desc",
            countQuery = "select count(s) from UserSanctionEntity s join UserEntity u on u.id = s.userId " + CONDITION)
    Page<Row> search(@Param("userUuid") String userUuid, @Param("type") SanctionTypeCode type, Pageable pageable);

    @Query(SELECT_ROW + " where s.id = :sanctionId")
    Optional<Row> findRow(@Param("sanctionId") Long sanctionId);

    @Query(SELECT_ROW + " where s.reportId = :reportId")
    Optional<Row> findRowByReportId(@Param("reportId") Long reportId);

    /** 취소하지 않은 제재 수 */
    long countByTypeAndCancelledAtIsNull(SanctionTypeCode type);

    /** 회원을 먼저 잠그려고 번호만 읽는다 */
    @Query("select s.userId from UserSanctionEntity s where s.id = :sanctionId")
    Optional<Long> findUserId(@Param("sanctionId") Long sanctionId);

    /** 취소하지 않은 제재 (받은 순서) */
    List<UserSanctionEntity> findByUserIdAndCancelledAtIsNullOrderByIdAsc(Long userId);

    /** since 뒤에 받은 제재의 점수 합계 (취소한 것은 뺀다) */
    @Query("select coalesce(sum(s.points), 0) from UserSanctionEntity s where s.userId = :userId and s.cancelledAt is null and s.startedAt > :since")
    long sumPoints(@Param("userId") Long userId, @Param("since") LocalDateTime since);

    @Query("""
            select count(s) > 0 from UserSanctionEntity s join UserEntity u on u.id = s.userId
            where u.uuid = :userUuid and s.cancelledAt is null and s.type = :type
            """)
    boolean existsActive(@Param("userUuid") String userUuid, @Param("type") SanctionTypeCode type);

    record Row(Long sanctionId, String userUuid, String nickname, Long reportId, ReportReasonCode violationCode, Integer points,
               Integer totalPoints, SanctionTypeCode type, LocalDateTime startedAt, LocalDateTime endsAt, LocalDateTime cancelledAt,
               String cancelReason, String cancelledByLoginId) {
    }
}
