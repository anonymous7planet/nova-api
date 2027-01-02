package com.nova.anonymousplanet.member.repository;

import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.core.constant.YesNoCode;
import com.nova.anonymousplanet.member.constant.ApplicationStatusCode;
import com.nova.anonymousplanet.member.entity.MemberApplicationEntity;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.repository
 * fileName : ReviewStatisticsRepository
 * author : Jinhong Min
 * date : 2027-01-02
 * description : 친구찾기·심사 통계
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2027-01-02      Jinhong Min      최초 생성
 * ==============================================
 */
public interface ReviewStatisticsRepository extends Repository<MemberApplicationEntity, Long> {

    /** 활동 중인 친구찾기 회원(since 뒤에 접속한 정상 회원)의 성별·생년월일 */
    @Query("""
            select new com.nova.anonymousplanet.member.repository.ReviewStatisticsRepository$Active(p.gender, p.birthDate)
            from UserProfileEntity p
            where p.accountStatus = :normal and p.friendEnabled = :yes and p.lastAccessAt >= :since
            """)
    List<Active> findActiveFriendMembers(@Param("normal") UserStatusCode normal, @Param("yes") YesNoCode yes, @Param("since") LocalDateTime since);

    /** 30일 미접속으로 끝났고 아직 돌아오지 않은 회원 수 */
    @Query("select count(p) from UserProfileEntity p where p.inactiveNoticeDay >= 30")
    long countInactiveEnded();

    @Query("""
            select new com.nova.anonymousplanet.member.repository.ReviewStatisticsRepository$Decision(
                a.stage, a.status, a.rejectCategory, a.createdAt, a.decidedAt)
            from MemberApplicationEntity a where a.status in :statuses and a.decidedAt >= :since
            """)
    List<Decision> findDecisions(@Param("statuses") Collection<ApplicationStatusCode> statuses, @Param("since") LocalDateTime since);

    record Active(com.nova.anonymousplanet.core.constant.GenderCode gender, LocalDate birthDate) {}

    record Decision(com.nova.anonymousplanet.member.constant.ApplicationStageCode stage, ApplicationStatusCode status,
                    com.nova.anonymousplanet.member.constant.RejectCategoryCode category, LocalDateTime appliedAt, LocalDateTime decidedAt) {}
}
