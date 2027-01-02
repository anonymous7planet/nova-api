package com.nova.anonymousplanet.member.repository;

import com.nova.anonymousplanet.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.member.entity.UserRecommendationEntity;
import com.nova.anonymousplanet.member.service.ProfileImageService;
import com.nova.anonymousplanet.core.constant.GenderCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.sample.constant.ServiceModeCode;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.repository
 * fileName : UserRecommendationRepository
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 회원 소개 저장소
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
public interface UserRecommendationRepository extends JpaRepository<UserRecommendationEntity, Long> {

    /** 어느 쪽이든 차단했거나 신고한 사이가 아니다. 신고는 처리 결과와 상관없고(기각 포함) 기간 제한도 없다 */
    String NOT_SEPARATED = """
              and not exists (select 1 from UserBlockEntity b
                              where (b.userId = :userId and b.targetUserId = p.id) or (b.userId = p.id and b.targetUserId = :userId))
              and not exists (select 1 from UserReportEntity rp
                              where (rp.reporterUserId = :userId and rp.reportedUserId = p.id) or (rp.reporterUserId = p.id and rp.reportedUserId = :userId))
            """;

    List<UserRecommendationEntity> findByUserIdAndRecommendedOnOrderBySortOrderAsc(Long userId, LocalDate recommendedOn);

    Optional<UserRecommendationEntity> findByUserIdAndTargetUserId(Long userId, Long targetUserId);

    /** 필수 항목을 다 채운 회원. DatingItemService.findMissing 과 같은 기준이다 */
    String COMPLETE = """
              and (select count(im) from UserProfileImageEntity im where im.userId = p.id) >=\s""" + ProfileImageService.DATING_MIN_COUNT + """

              and exists (select 1 from UserProfileImageEntity ip where ip.userId = p.id and ip.idPhoto = com.nova.anonymousplanet.core.constant.YesNoCode.YES)
              and exists (select 1 from UserHobbyEntity h where h.userId = p.id)
              and exists (select 1 from UserIntroductionEntity i where i.userId = p.id)
              and exists (select 1 from UserIdealEntity w where w.userId = p.id)
              and p.height is not null and p.jobCategory is not null and p.educationLevel is not null and p.religion is not null
              and p.isSmoker is not null and p.isDrinker is not null
              and (p.serviceMode <> com.nova.anonymousplanet.sample.constant.ServiceModeCode.MATCH
                   or (p.incomeRange is not null and p.bodyType is not null
                       and p.maritalStatus is not null and p.hasChildren is not null and p.marriagePlan is not null and p.siblingOrder is not null
                       and p.mbti is not null and p.bloodType is not null))
            """;

    /**
     * 소개팅/맞선을 켜고 같은 서비스를 쓰는, 소개할 수 있는 회원. 소개팅/맞선에서 친구 요청이 오갔거나 어느 쪽이든 차단·신고한 사이는 뺀다.
     * 태어난 날이 bornAfter 뒤이고 bornUntil 까지인 회원만. bornAfter 가 null 이면 나이가 많은 쪽은 제한하지 않는다
     */
    String RECOMMENDABLE = """
            select p from UserProfileEntity p
            where p.gender = :gender and p.serviceMode = :mode and p.datingEnabled = com.nova.anonymousplanet.core.constant.YesNoCode.YES and p.accountStatus = :status and p.id <> :userId
              and (:bornAfter is null or p.birthDate > :bornAfter)
              and p.birthDate <= :bornUntil
              and (p.lastAccessAt is null or p.lastAccessAt > local datetime - 7 day)
              and not exists (select 1 from FriendRequestEntity f
                              where f.mode = com.nova.anonymousplanet.member.constant.MemberModeCode.DATING
                                and ((f.requesterUserId = :userId and f.receiverUserId = p.id) or (f.requesterUserId = p.id and f.receiverUserId = :userId)))
            """ + COMPLETE + NOT_SEPARATED;

    /** 나에게 아직 소개하지 않은 회원. 최근에 로그인한 회원부터 */
    @Query(RECOMMENDABLE + """
              and not exists (select 1 from UserRecommendationEntity r where r.userId = :userId and r.targetUserId = p.id)
            order by p.lastLoginAt desc, p.id desc
            """)
    List<UserProfileEntity> findCandidates(@Param("userId") Long userId, @Param("mode") ServiceModeCode mode, @Param("gender") GenderCode gender,
                                           @Param("status") UserStatusCode status,
                                           @Param("bornAfter") LocalDate bornAfter, @Param("bornUntil") LocalDate bornUntil, Limit limit);

    /** 관리자가 이어 줄 수 있는 회원. 한쪽에게만 소개된 사이는 넣고, 서로 소개된 사이만 뺀다. targetId 를 주면 그 회원만 찾는다 */
    @Query(RECOMMENDABLE + """
              and (:targetId is null or p.id = :targetId)
              and not (exists (select 1 from UserRecommendationEntity r where r.userId = :userId and r.targetUserId = p.id)
                       and exists (select 1 from UserRecommendationEntity r2 where r2.userId = p.id and r2.targetUserId = :userId))
            order by p.lastLoginAt desc, p.id desc
            """)
    List<UserProfileEntity> findManualCandidates(@Param("userId") Long userId, @Param("mode") ServiceModeCode mode, @Param("gender") GenderCode gender,
                                                 @Param("status") UserStatusCode status,
                                                 @Param("bornAfter") LocalDate bornAfter, @Param("bornUntil") LocalDate bornUntil,
                                                 @Param("targetId") Long targetId, Limit limit);

    /** 소개한 뒤 정지·탈퇴했거나 차단·신고한 회원을 뺀, 지금 볼 수 있는 회원 */
    @Query("""
            select p from UserProfileEntity p
            where p.id in :targetUserIds and p.accountStatus = :status
            """ + NOT_SEPARATED)
    List<UserProfileEntity> findVisible(@Param("userId") Long userId, @Param("targetUserIds") Collection<Long> targetUserIds,
                                        @Param("status") UserStatusCode status);

    /** 이 회원들과 나 사이의 소개. 어느 쪽에 소개됐든 점수는 같은 뜻이다 */
    @Query("""
            select r from UserRecommendationEntity r
            where (r.userId = :userId and r.targetUserId in :otherUserIds) or (r.targetUserId = :userId and r.userId in :otherUserIds)
            """)
    List<UserRecommendationEntity> findBetween(@Param("userId") Long userId, @Param("otherUserIds") Collection<Long> otherUserIds);

    /** 그날 limit 번 이상 소개된 회원 */
    @Query("""
            select r.targetUserId from UserRecommendationEntity r
            where r.recommendedOn = :recommendedOn
            group by r.targetUserId having count(r) >= :limit
            """)
    List<Long> findTargetsShownAtLeast(@Param("recommendedOn") LocalDate recommendedOn, @Param("limit") long limit);

    long countByUserId(Long userId);
}
