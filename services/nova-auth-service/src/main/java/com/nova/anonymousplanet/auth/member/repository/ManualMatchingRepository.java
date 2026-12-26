package com.nova.anonymousplanet.auth.member.repository;

import com.nova.anonymousplanet.auth.member.entity.FriendRequestEntity;
import com.nova.anonymousplanet.auth.member.entity.ManualMatchingEntity;
import com.nova.anonymousplanet.auth.member.entity.UserRecommendationEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.repository
 * fileName : ManualMatchingRepository
 * author : Jinhong Min
 * date : 2026-12-26
 * description : 수동 매칭 기록과 그 결과 조회
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-26      Jinhong Min      최초 생성
 * ==============================================
 */
public interface ManualMatchingRepository extends JpaRepository<ManualMatchingEntity, Long> {

    /** 최근 순 */
    @Query(value = """
            select new com.nova.anonymousplanet.auth.member.repository.ManualMatchingRepository$Row(m, operator.loginId)
            from ManualMatchingEntity m
            left join UserEntity operator on operator.id = m.matchedBy
            order by m.id desc
            """,
            countQuery = "select count(m) from ManualMatchingEntity m")
    Page<Row> findRows(Pageable pageable);

    /** 개인정보를 지운 회원의 닉네임은 null */
    @Query("""
            select new com.nova.anonymousplanet.auth.member.repository.ManualMatchingRepository$Member(p.id, u.uuid, p.nickname)
            from UserProfileEntity p join p.user u where p.id in :userIds
            """)
    List<Member> findMembers(@Param("userIds") Collection<Long> userIds);

    @Query("select r from UserRecommendationEntity r where r.manualMatchingId in :matchingIds")
    List<UserRecommendationEntity> findRecommendations(@Param("matchingIds") Collection<Long> matchingIds);

    @Query("select f from FriendRequestEntity f where f.mode = com.nova.anonymousplanet.auth.member.constant.MemberModeCode.DATING and f.requesterUserId in :userIds and f.receiverUserId in :userIds")
    List<FriendRequestEntity> findRequests(@Param("userIds") Collection<Long> userIds);

    record Row(ManualMatchingEntity matching, String operatorLoginId) {
    }

    record Member(Long userId, String uuid, String nickname) {
    }
}
