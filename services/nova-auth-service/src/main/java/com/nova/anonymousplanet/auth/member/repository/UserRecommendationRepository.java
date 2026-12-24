package com.nova.anonymousplanet.auth.member.repository;

import com.nova.anonymousplanet.auth.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.auth.member.entity.UserRecommendationEntity;
import com.nova.anonymousplanet.core.constant.GenderCode;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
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
 * packageName : com.nova.anonymousplanet.auth.member.repository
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

    List<UserRecommendationEntity> findByUserIdAndRecommendedOnOrderBySortOrderAsc(Long userId, LocalDate recommendedOn);

    Optional<UserRecommendationEntity> findByUserIdAndTargetUserId(Long userId, Long targetUserId);

    /** 소개할 수 있는 회원. 이미 소개했거나 어느 쪽이든 차단한 사이는 뺀다. 최근에 로그인한 회원부터 */
    @Query("""
            select p from UserProfileEntity p
            join fetch p.user u
            left join fetch u.privacy
            where p.gender = :gender and u.role = :role and u.status = :status and u.id <> :userId
              and not exists (select 1 from UserRecommendationEntity r where r.userId = :userId and r.targetUserId = u.id)
              and not exists (select 1 from UserBlockEntity b
                              where (b.userId = :userId and b.targetUserId = u.id) or (b.userId = u.id and b.targetUserId = :userId))
            order by u.lastLoginAt desc, u.id desc
            """)
    List<UserProfileEntity> findCandidates(@Param("userId") Long userId, @Param("gender") GenderCode gender,
                                           @Param("role") UserRoleCode role, @Param("status") UserStatusCode status, Limit limit);

    /** 소개한 뒤 정지·탈퇴했거나 차단한 회원을 뺀, 지금 볼 수 있는 회원 */
    @Query("""
            select p from UserProfileEntity p
            join fetch p.user u
            left join fetch u.privacy
            where u.id in :targetUserIds and u.status = :status
              and not exists (select 1 from UserBlockEntity b
                              where (b.userId = :userId and b.targetUserId = u.id) or (b.userId = u.id and b.targetUserId = :userId))
            """)
    List<UserProfileEntity> findVisible(@Param("userId") Long userId, @Param("targetUserIds") Collection<Long> targetUserIds,
                                        @Param("status") UserStatusCode status);

    /** 그날 limit 번 이상 소개된 회원 */
    @Query("""
            select r.targetUserId from UserRecommendationEntity r
            where r.recommendedOn = :recommendedOn
            group by r.targetUserId having count(r) >= :limit
            """)
    List<Long> findTargetsShownAtLeast(@Param("recommendedOn") LocalDate recommendedOn, @Param("limit") long limit);
}
