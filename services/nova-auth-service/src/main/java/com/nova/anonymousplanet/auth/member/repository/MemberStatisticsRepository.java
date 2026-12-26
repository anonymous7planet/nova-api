package com.nova.anonymousplanet.auth.member.repository;

import com.nova.anonymousplanet.auth.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.core.constant.GenderCode;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.sample.constant.ServiceModeCode;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.repository
 * fileName : MemberStatisticsRepository
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 회원 통계 집계. 회원을 한 명씩 읽지 않고 DB에서 세어 숫자만 가져온다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
public interface MemberStatisticsRepository extends Repository<UserProfileEntity, Long> {

    /** 회원 수, 정지 회원 수, 최근 로그인 회원 수와 연령대별 회원 수. bornAfterN 은 "이 날보다 늦게 태어났으면 만 N세가 안 됨"이다 */
    @Query("""
            select new com.nova.anonymousplanet.auth.member.repository.MemberStatisticsRepository$Totals(
                count(p),
                count(case when p.user.status = :suspended then 1 end),
                count(case when p.user.lastLoginAt >= :loginSince then 1 end),
                count(case when p.birthDate > :bornAfter20 then 1 end),
                count(case when p.birthDate > :bornAfter30 then 1 end),
                count(case when p.birthDate > :bornAfter40 then 1 end),
                count(case when p.birthDate > :bornAfter50 then 1 end),
                count(case when p.birthDate > :bornAfter60 then 1 end),
                count(p.birthDate))
            from UserProfileEntity p
            where p.user.role = :role and p.user.status <> :withdrawn
            """)
    Totals countTotals(@Param("role") UserRoleCode role, @Param("withdrawn") UserStatusCode withdrawn,
                       @Param("suspended") UserStatusCode suspended, @Param("loginSince") LocalDateTime loginSince,
                       @Param("bornAfter20") LocalDate bornAfter20, @Param("bornAfter30") LocalDate bornAfter30,
                       @Param("bornAfter40") LocalDate bornAfter40, @Param("bornAfter50") LocalDate bornAfter50,
                       @Param("bornAfter60") LocalDate bornAfter60);

    @Query("""
            select new com.nova.anonymousplanet.auth.member.repository.MemberStatisticsRepository$GenderCount(p.gender, count(p))
            from UserProfileEntity p
            where p.user.role = :role and p.user.status <> :withdrawn
            group by p.gender
            """)
    List<GenderCount> countByGender(@Param("role") UserRoleCode role, @Param("withdrawn") UserStatusCode withdrawn);

    @Query("""
            select new com.nova.anonymousplanet.auth.member.repository.MemberStatisticsRepository$ServiceModeCount(p.serviceMode, count(p))
            from UserProfileEntity p
            where p.user.role = :role and p.user.status <> :withdrawn
              and (p.serviceMode = com.nova.anonymousplanet.sample.constant.ServiceModeCode.NONE
                   or p.datingEnabled = com.nova.anonymousplanet.core.constant.YesNoCode.YES)
            group by p.serviceMode
            """)
    List<ServiceModeCount> countByServiceMode(@Param("role") UserRoleCode role, @Param("withdrawn") UserStatusCode withdrawn);

    /** 이 시각부터의 가입자 수를 1시간 단위로 묶어 센다 (서버 시간대). 탈퇴한 사람도 센다. 한국 날짜로 묶는 것은 부르는 쪽이 한다 */
    @Query("""
            select new com.nova.anonymousplanet.auth.member.repository.MemberStatisticsRepository$HourlySignup(
                cast(p.user.createdAt as LocalDate), hour(p.user.createdAt), count(p))
            from UserProfileEntity p
            where p.user.role = :role and p.user.createdAt >= :since
            group by cast(p.user.createdAt as LocalDate), hour(p.user.createdAt)
            """)
    List<HourlySignup> countSignupsByHour(@Param("role") UserRoleCode role, @Param("since") LocalDateTime since);

    /** under20~under60 은 그 나이가 안 된 회원을 모두 센 누적 값이다 (30세 미만에는 20세 미만도 들어간다) */
    record Totals(Long total, Long suspended, Long recentLogin,
                  Long under20, Long under30, Long under40, Long under50, Long under60, Long withBirthDate) {}

    record GenderCount(GenderCode gender, Long count) {}

    record ServiceModeCount(ServiceModeCode serviceMode, Long count) {}

    record HourlySignup(LocalDate date, Integer hour, Long count) {}
}
