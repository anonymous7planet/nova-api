package com.nova.anonymousplanet.member.repository;

import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Query;
import java.time.LocalDate;
import java.util.Collection;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Page;
import com.nova.anonymousplanet.member.constant.ApplicationStatusCode;
import com.nova.anonymousplanet.member.constant.AppealStatusCode;
import com.nova.anonymousplanet.member.constant.ApplicationStageCode;
import com.nova.anonymousplanet.member.entity.MemberApplicationEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface MemberApplicationRepository extends JpaRepository<MemberApplicationEntity, Long> {

    Optional<MemberApplicationEntity> findFirstByUserIdAndStageOrderByIdDesc(Long userId, ApplicationStageCode stage);

    List<MemberApplicationEntity> findByUserIdOrderByIdDesc(Long userId);

    /** 반려 때의 사진을 남겨 둔 신청 */
    List<MemberApplicationEntity> findByUserIdAndPhotoKeysNotNull(Long userId);

    List<MemberApplicationEntity> findByUserIdAndStageOrderByIdDesc(Long userId, ApplicationStageCode stage);

    /** 담당자 조건. any 가 true 면 모두, 아니면 none(없음)·mine(나)·others(다른 관리자) 중 참인 것 */
    String BY_ASSIGNEE = " and (:any = true or (:none = true and a.assigneeId is null)"
            + " or (:mine = true and a.assigneeId = :me) or (:others = true and a.assigneeId <> :me))";

    /** 신청 횟수·나이 조건. attempt 는 0(모두)·1(처음)·2(다시), 나이는 anyAge 가 false 일 때만 태어난 날이 (after, until] */
    String BY_APPLICANT = " and (:attempt = 0 or (:attempt = 1 and a.attemptNo = 1) or (:attempt = 2 and a.attemptNo > 1))"
            + " and (:anyAge = true or exists (select 1 from UserProfileEntity p where p.id = a.userId"
            + " and p.birthDate > :bornAfter and p.birthDate <= :bornUntil))";

    @Query("select a from MemberApplicationEntity a where a.stage = :stage and a.status = :status" + BY_ASSIGNEE + BY_APPLICANT)
    Page<MemberApplicationEntity> search(@Param("stage") ApplicationStageCode stage, @Param("status") ApplicationStatusCode status,
                                         @Param("any") boolean any, @Param("none") boolean none, @Param("mine") boolean mine,
                                         @Param("others") boolean others, @Param("me") Long me, @Param("attempt") int attempt, @Param("anyAge") boolean anyAge,
                                         @Param("bornAfter") LocalDate bornAfter, @Param("bornUntil") LocalDate bornUntil, Pageable pageable);

    @Query("select a from MemberApplicationEntity a where a.stage = :stage and a.appealStatus = :appealStatus" + BY_ASSIGNEE + BY_APPLICANT)
    Page<MemberApplicationEntity> searchAppeals(@Param("stage") ApplicationStageCode stage, @Param("appealStatus") AppealStatusCode appealStatus,
                                                @Param("any") boolean any, @Param("none") boolean none, @Param("mine") boolean mine,
                                                @Param("others") boolean others, @Param("me") Long me, @Param("attempt") int attempt, @Param("anyAge") boolean anyAge,
                                         @Param("bornAfter") LocalDate bornAfter, @Param("bornUntil") LocalDate bornUntil, Pageable pageable);

    List<MemberApplicationEntity> findByStatusIn(Collection<ApplicationStatusCode> statuses);

    long countByStageAndStatus(ApplicationStageCode stage, ApplicationStatusCode status);

    long countByStageAndStatusIn(ApplicationStageCode stage, Collection<ApplicationStatusCode> statuses);

    long countByStageAndStatusInAndCreatedAtBefore(ApplicationStageCode stage, Collection<ApplicationStatusCode> statuses, java.time.LocalDateTime before);

    long countByStageAndStatusInAndDecidedAtGreaterThanEqual(ApplicationStageCode stage, Collection<ApplicationStatusCode> statuses, java.time.LocalDateTime since);

    long countByStageAndCreatedAtGreaterThanEqual(ApplicationStageCode stage, java.time.LocalDateTime since);
}
