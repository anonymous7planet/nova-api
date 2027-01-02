package com.nova.anonymousplanet.member.repository;

import com.nova.anonymousplanet.sample.constant.ServiceModeCode;
import com.nova.anonymousplanet.member.constant.FriendRequestStatusCode;
import com.nova.anonymousplanet.member.entity.FriendRequestEntity;
import com.nova.anonymousplanet.member.entity.MatchingWeightEntity;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.repository
 * fileName : MatchingStatisticsRepository
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 매칭 통계 조회. 탈퇴한 회원의 기록도 센다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
public interface MatchingStatisticsRepository extends Repository<FriendRequestEntity, Long> {

    /** 이 날부터 소개한 기록을 점수별로 센다. manual 이 true 면 관리자가 이어 준 소개만, false 면 자동 소개만. 요청과 친구는 소개받은 회원이 보낸 요청만 본다 */
    @Query("""
            select new com.nova.anonymousplanet.member.repository.MatchingStatisticsRepository$ScoreCount(
                r.totalScore, count(r), count(r.viewedAt), count(f.id), count(f.acceptedAt))
            from UserRecommendationEntity r
            left join FriendRequestEntity f on f.mode = com.nova.anonymousplanet.member.constant.MemberModeCode.DATING
                and f.requesterUserId = r.userId and f.receiverUserId = r.targetUserId
            where r.recommendedOn >= :from
              and ((:manual = true and r.manualMatchingId is not null) or (:manual = false and r.manualMatchingId is null))
              and (:service is null or r.serviceMode = :service)
            group by r.totalScore
            """)
    List<ScoreCount> countByScore(@Param("from") LocalDate from, @Param("manual") boolean manual, @Param("service") ServiceModeCode service);

    /** 이 날부터 소개한 기록을 점수 비율별로 센다. 관리자가 이어 준 소개는 비율의 효과가 아니므로 뺀다. 최근 비율부터 */
    @Query("""
            select new com.nova.anonymousplanet.member.repository.MatchingStatisticsRepository$WeightCount(
                w, count(r), count(r.viewedAt), count(f.id), count(f.acceptedAt))
            from UserRecommendationEntity r
            join MatchingWeightEntity w on w.id = r.weightId
            left join FriendRequestEntity f on f.mode = com.nova.anonymousplanet.member.constant.MemberModeCode.DATING
                and f.requesterUserId = r.userId and f.receiverUserId = r.targetUserId
            where r.recommendedOn >= :from and r.manualMatchingId is null and (:service is null or r.serviceMode = :service)
            group by w
            order by w.id desc
            """)
    List<WeightCount> countByWeight(@Param("from") LocalDate from, @Param("service") ServiceModeCode service);

    /** 이 시각부터 보낸 요청의 결과. expiredUntil 까지 보낸 PENDING 은 기간이 끝난 것이다 */
    @Query("""
            select new com.nova.anonymousplanet.member.repository.MatchingStatisticsRepository$RequestCount(
                count(f),
                count(f.acceptedAt),
                count(case when f.status = :rejected then 1 end),
                count(case when f.status = :pending and f.requestedAt > :expiredUntil then 1 end),
                count(case when f.status = :pending and f.requestedAt <= :expiredUntil then 1 end),
                count(case when f.status = :cancelled then 1 end),
                count(case when f.status = :ended and f.acceptedAt is null then 1 end))
            from FriendRequestEntity f
            where f.mode = com.nova.anonymousplanet.member.constant.MemberModeCode.DATING and f.requestedAt >= :since and (:service is null or f.serviceMode = :service)
            """)
    RequestCount countRequests(@Param("since") LocalDateTime since, @Param("expiredUntil") LocalDateTime expiredUntil,
                               @Param("pending") FriendRequestStatusCode pending, @Param("rejected") FriendRequestStatusCode rejected,
                               @Param("cancelled") FriendRequestStatusCode cancelled, @Param("ended") FriendRequestStatusCode ended,
                               @Param("service") ServiceModeCode service);

    @Query("""
            select new com.nova.anonymousplanet.member.repository.MatchingStatisticsRepository$DailyCount(r.recommendedOn, count(r))
            from UserRecommendationEntity r where r.recommendedOn >= :from and (:service is null or r.serviceMode = :service) group by r.recommendedOn
            """)
    List<DailyCount> countRecommendationsByDay(@Param("from") LocalDate from, @Param("service") ServiceModeCode service);

    /** 1시간 단위로 센다 (서버 시간대). 한국 날짜로 묶는 것은 부르는 쪽이 한다 */
    @Query("""
            select new com.nova.anonymousplanet.member.repository.MatchingStatisticsRepository$HourlyCount(
                cast(f.requestedAt as LocalDate), hour(f.requestedAt), count(f))
            from FriendRequestEntity f where f.mode = com.nova.anonymousplanet.member.constant.MemberModeCode.DATING and f.requestedAt >= :since and (:service is null or f.serviceMode = :service)
            group by cast(f.requestedAt as LocalDate), hour(f.requestedAt)
            """)
    List<HourlyCount> countRequestsByHour(@Param("since") LocalDateTime since, @Param("service") ServiceModeCode service);

    @Query("""
            select new com.nova.anonymousplanet.member.repository.MatchingStatisticsRepository$HourlyCount(
                cast(f.acceptedAt as LocalDate), hour(f.acceptedAt), count(f))
            from FriendRequestEntity f where f.mode = com.nova.anonymousplanet.member.constant.MemberModeCode.DATING and f.acceptedAt >= :since and (:service is null or f.serviceMode = :service)
            group by cast(f.acceptedAt as LocalDate), hour(f.acceptedAt)
            """)
    List<HourlyCount> countFriendsByHour(@Param("since") LocalDateTime since, @Param("service") ServiceModeCode service);

    record ScoreCount(Integer score, Long recommendations, Long viewed, Long requests, Long friends) {}

    record WeightCount(MatchingWeightEntity weight, Long recommendations, Long viewed, Long requests, Long friends) {}

    record RequestCount(Long total, Long accepted, Long rejected, Long pending, Long expired, Long cancelled, Long separated) {}

    record DailyCount(LocalDate date, Long count) {}

    record HourlyCount(LocalDate date, Integer hour, Long count) {}
}
