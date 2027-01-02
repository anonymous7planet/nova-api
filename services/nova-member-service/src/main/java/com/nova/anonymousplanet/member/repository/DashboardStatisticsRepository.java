package com.nova.anonymousplanet.member.repository;

import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.core.constant.YesNoCode;
import com.nova.anonymousplanet.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.sample.constant.ServiceModeCode;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.repository
 * fileName : DashboardStatisticsRepository
 * author : Jinhong Min
 * date : 2027-01-02
 * description : 대시보드의 회원 종류별 수
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2027-01-02      Jinhong Min      최초 생성
 * ==============================================
 */
public interface DashboardStatisticsRepository extends Repository<UserProfileEntity, Long> {

    /**
     * 회원 종류 하나의 현황. dating 이 N 이면 일반회원, Y 면 service 의 회원이다.
     * 지금 수는 가입 승인된 회원만, 오늘(today 부터) 시작·그만둠·탈퇴는 그 일시로 센다
     */
    @Query("""
            select new com.nova.anonymousplanet.member.repository.DashboardStatisticsRepository$TypeCount(
                count(case when p.accountStatus in (:normal, :suspended) and p.datingEnabled = :dating then 1 end),
                count(case when p.accountStatus = :suspended and p.datingEnabled = :dating then 1 end),
                count(case when p.accountStatus = :normal and p.datingEnabled = :dating and p.dormantAt is not null then 1 end),
                count(case when p.accountStatus = :normal and p.datingEnabled = :dating and p.dormantAt is null and p.lastAccessAt <= :soonBefore then 1 end),
                count(case when :dating = :yes and p.serviceMode = :service and (
                    (:service = :date and p.datingApprovedAt >= :today) or (:service <> :date and p.matchApprovedAt >= :today)) then 1 end),
                count(case when :dating = :yes and p.serviceMode = :service and p.datingEndedAt >= :today then 1 end),
                count(case when p.accountStatus = :withdrawn and p.withdrawnAt >= :today and p.datingEnabled = :dating
                    and (:dating <> :yes or p.serviceMode = :service) then 1 end))
            from UserProfileEntity p
            where (:dating <> :yes or p.serviceMode = :service)
            """)
    TypeCount countType(@Param("dating") YesNoCode dating, @Param("service") ServiceModeCode service, @Param("yes") YesNoCode yes,
                        @Param("date") ServiceModeCode date, @Param("normal") UserStatusCode normal, @Param("suspended") UserStatusCode suspended,
                        @Param("withdrawn") UserStatusCode withdrawn, @Param("soonBefore") LocalDateTime soonBefore, @Param("today") LocalDateTime today);

    record TypeCount(Long total, Long suspended, Long dormant, Long dormantSoon, Long started, Long stopped, Long withdrawn) {}
}
