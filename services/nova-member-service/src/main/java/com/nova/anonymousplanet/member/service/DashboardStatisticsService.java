package com.nova.anonymousplanet.member.service;

import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.core.constant.YesNoCode;
import com.nova.anonymousplanet.member.constant.ApplicationStageCode;
import com.nova.anonymousplanet.member.constant.ApplicationStatusCode;
import com.nova.anonymousplanet.member.dto.v1.DashboardStatisticsDto;
import com.nova.anonymousplanet.member.repository.DashboardStatisticsRepository;
import com.nova.anonymousplanet.member.repository.MemberApplicationRepository;
import com.nova.anonymousplanet.sample.constant.ServiceModeCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.service
 * fileName : DashboardStatisticsService
 * author : Jinhong Min
 * date : 2027-01-02
 * description : 대시보드의 회원 종류별·승인 대기 현황 (ADM-02)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2027-01-02      Jinhong Min      최초 생성
 * ==============================================
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DashboardStatisticsService {

    private static final ZoneId DAY_ZONE = ZoneId.of("Asia/Seoul");
    private static final long SMALL = 5;
    private static final int DORMANT_SOON_DAYS = 23;
    private static final List<ApplicationStatusCode> WAITING = List.of(ApplicationStatusCode.WAITING, ApplicationStatusCode.ESCALATED);

    private final DashboardStatisticsRepository dashboardStatisticsRepository;
    private final MemberApplicationRepository applicationRepository;
    private final Clock clock;

    public List<DashboardStatisticsDto.MemberTypeResponse> getMemberTypes(UserRoleCode viewer) {
        return List.of(memberType("GENERAL", YesNoCode.NO, ServiceModeCode.DATE, viewer),
                memberType("DATE", YesNoCode.YES, ServiceModeCode.DATE, viewer),
                memberType("MATCH", YesNoCode.YES, ServiceModeCode.MATCH, viewer));
    }

    public List<DashboardStatisticsDto.ApprovalResponse> getApprovals(UserRoleCode viewer) {
        LocalDateTime now = LocalDateTime.now(clock);
        LocalDateTime today = today();
        return Arrays.stream(ApplicationStageCode.values()).map(stage -> new DashboardStatisticsDto.ApprovalResponse(stage,
                mask(applicationRepository.countByStageAndStatusIn(stage, WAITING), viewer),
                mask(applicationRepository.countByStageAndStatusInAndCreatedAtBefore(stage, WAITING,
                        now.minusHours(stage == ApplicationStageCode.MATCH ? 72 : 24)), viewer),
                mask(applicationRepository.countByStageAndCreatedAtGreaterThanEqual(stage, today), viewer),
                mask(applicationRepository.countByStageAndStatusInAndDecidedAtGreaterThanEqual(stage, List.of(ApplicationStatusCode.APPROVED), today), viewer),
                mask(applicationRepository.countByStageAndStatusInAndDecidedAtGreaterThanEqual(stage, List.of(ApplicationStatusCode.REJECTED), today), viewer)))
                .toList();
    }

    private DashboardStatisticsDto.MemberTypeResponse memberType(String type, YesNoCode dating, ServiceModeCode service, UserRoleCode viewer) {
        LocalDateTime today = today();
        DashboardStatisticsRepository.TypeCount count = dashboardStatisticsRepository.countType(dating, service, YesNoCode.YES, ServiceModeCode.DATE,
                UserStatusCode.NORMAL, UserStatusCode.SUSPENDED, UserStatusCode.WITHDRAWN, LocalDateTime.now(clock).minusDays(DORMANT_SOON_DAYS), today);
        // 일반회원의 "시작"은 가입 승인이다
        long started = dating == YesNoCode.NO ? applicationRepository.countByStageAndStatusInAndDecidedAtGreaterThanEqual(
                ApplicationStageCode.SIGNUP, List.of(ApplicationStatusCode.APPROVED), today) : count.started();
        return new DashboardStatisticsDto.MemberTypeResponse(type, mask(count.total(), viewer),
                mask(count.total() - count.suspended() - count.dormant() - count.dormantSoon(), viewer),
                mask(count.dormantSoon(), viewer), mask(count.dormant(), viewer), mask(count.suspended(), viewer),
                mask(started, viewer), mask(count.stopped(), viewer), mask(count.withdrawn(), viewer));
    }

    /** 오늘(한국 시간 0시)이 시작하는 서버 시각 */
    private LocalDateTime today() {
        return LocalDate.now(clock.withZone(DAY_ZONE)).atStartOfDay(DAY_ZONE).withZoneSameInstant(clock.getZone()).toLocalDateTime();
    }

    /** 분석가에게는 적은 수를 주지 않는다 (ADM-R4) */
    private static Long mask(long count, UserRoleCode viewer) {
        return viewer == UserRoleCode.ANALYST && count < SMALL ? null : count;
    }
}
