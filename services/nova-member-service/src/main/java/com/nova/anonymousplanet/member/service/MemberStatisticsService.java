package com.nova.anonymousplanet.member.service;

import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.member.dto.v1.MemberStatisticsDto;
import com.nova.anonymousplanet.member.repository.MemberStatisticsRepository;
import com.nova.anonymousplanet.core.constant.BaseEnum;
import com.nova.anonymousplanet.core.constant.GenderCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.sample.constant.ServiceModeCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.service
 * fileName : MemberStatisticsService
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 관리자 대시보드용 회원 통계. 하루는 가입 인원 제한과 같이 한국 시간 0시부터 센다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MemberStatisticsService {

    private static final ZoneId DAY_ZONE = ZoneId.of("Asia/Seoul");
    private static final int RECENT_LOGIN_DAYS = 7;
    private static final String UNKNOWN = "UNKNOWN";

    private final MemberStatisticsRepository memberStatisticsRepository;
    private final Clock clock;

    /** 이보다 적은 수는 분석가에게 보여 주지 않는다 (ADM-R4). 누구인지 짐작할 수 있어서다 */
    private static final long SMALL = 5;

    /** 분석가가 보는 회원 현황. 적은 수는 null 이다 */
    public MemberStatisticsDto.MembersResponse getMembers(UserRoleCode viewer) {
        MemberStatisticsDto.MembersResponse members = getMembers();
        if (viewer != UserRoleCode.ANALYST) {
            return members;
        }
        return new MemberStatisticsDto.MembersResponse(mask(members.todaySignups()), mask(members.yesterdaySignups()), mask(members.totalMembers()),
                mask(members.suspendedMembers()), mask(members.recentLoginMembers()),
                mask(members.genders()), mask(members.ageGroups()), mask(members.serviceModes()));
    }

    public List<MemberStatisticsDto.DailySignupResponse> getDailySignups(int days, UserRoleCode viewer) {
        List<MemberStatisticsDto.DailySignupResponse> signups = getDailySignups(days);
        return viewer != UserRoleCode.ANALYST ? signups
                : signups.stream().map(s -> new MemberStatisticsDto.DailySignupResponse(s.date(), mask(s.count()))).toList();
    }

    private static Long mask(Long count) {
        return count < SMALL ? null : count;
    }

    private static List<MemberStatisticsDto.CountResponse> mask(List<MemberStatisticsDto.CountResponse> counts) {
        return counts.stream().map(c -> new MemberStatisticsDto.CountResponse(c.code(), mask(c.count()))).toList();
    }

    /** 회원 현황 */
    public MemberStatisticsDto.MembersResponse getMembers() {
        LocalDate today = today();
        MemberStatisticsRepository.Totals totals = memberStatisticsRepository.countTotals(
                UserStatusCode.WITHDRAWN, UserStatusCode.SUSPENDED,
                LocalDateTime.now(clock).minusDays(RECENT_LOGIN_DAYS),
                today.minusYears(20), today.minusYears(30), today.minusYears(40), today.minusYears(50), today.minusYears(60));

        Map<GenderCode, Long> genders = new HashMap<>(); // 값을 정하지 않은 회원은 null 로 묶인다
        memberStatisticsRepository.countByGender(UserStatusCode.WITHDRAWN)
                .forEach(row -> genders.put(row.gender(), row.count()));
        Map<ServiceModeCode, Long> modes = new HashMap<>();
        memberStatisticsRepository.countByServiceMode(UserStatusCode.WITHDRAWN)
                .forEach(row -> modes.put(row.serviceMode(), row.count()));

        Map<LocalDate, Long> signups = signupsByDay(today.minusDays(1));
        return new MemberStatisticsDto.MembersResponse(
                signups.getOrDefault(today, 0L), signups.getOrDefault(today.minusDays(1), 0L),
                totals.total(), totals.suspended(), totals.recentLogin(),
                counts(GenderCode.values(), genders), ageGroups(totals), counts(ServiceModeCode.values(), modes));
    }

    /** 오늘까지 days 일의 날짜별 가입자 수. 오래된 날부터이고, 가입자가 없는 날은 0이다 */
    public List<MemberStatisticsDto.DailySignupResponse> getDailySignups(int days) {
        LocalDate today = today();
        LocalDate from = today.minusDays(days - 1L);
        Map<LocalDate, Long> signups = signupsByDay(from);
        return from.datesUntil(today.plusDays(1))
                .map(date -> new MemberStatisticsDto.DailySignupResponse(date, signups.getOrDefault(date, 0L)))
                .toList();
    }

    private LocalDate today() {
        return LocalDate.now(clock.withZone(DAY_ZONE));
    }

    /** 가입 일시는 서버 시간대로 저장되므로, 1시간 단위로 센 값을 한국 날짜로 바꿔 더한다 */
    private Map<LocalDate, Long> signupsByDay(LocalDate from) {
        LocalDateTime since = from.atStartOfDay(DAY_ZONE).withZoneSameInstant(clock.getZone()).toLocalDateTime();
        Map<LocalDate, Long> signups = new HashMap<>();
        memberStatisticsRepository.countSignupsByHour(since).forEach(row -> signups.merge(
                row.date().atTime(row.hour(), 0).atZone(clock.getZone()).withZoneSameInstant(DAY_ZONE).toLocalDate(),
                row.count(), Long::sum));
        return signups;
    }

    private static List<MemberStatisticsDto.CountResponse> ageGroups(MemberStatisticsRepository.Totals totals) {
        List<MemberStatisticsDto.CountResponse> groups = new ArrayList<>(List.of(
                new MemberStatisticsDto.CountResponse("UNDER_20", totals.under20()),
                new MemberStatisticsDto.CountResponse("20S", totals.under30() - totals.under20()),
                new MemberStatisticsDto.CountResponse("30S", totals.under40() - totals.under30()),
                new MemberStatisticsDto.CountResponse("40S", totals.under50() - totals.under40()),
                new MemberStatisticsDto.CountResponse("50S", totals.under60() - totals.under50()),
                new MemberStatisticsDto.CountResponse("OVER_60", totals.withBirthDate() - totals.under60())));
        addUnknown(groups, totals.total() - totals.withBirthDate());
        return groups;
    }

    private static <E extends BaseEnum<String>> List<MemberStatisticsDto.CountResponse> counts(E[] codes, Map<E, Long> counts) {
        List<MemberStatisticsDto.CountResponse> result = new ArrayList<>();
        for (E code : codes) {
            result.add(new MemberStatisticsDto.CountResponse(code.getCode(), counts.getOrDefault(code, 0L)));
        }
        addUnknown(result, counts.getOrDefault(null, 0L));
        return result;
    }

    private static void addUnknown(List<MemberStatisticsDto.CountResponse> counts, long unknown) {
        if (unknown > 0) {
            counts.add(new MemberStatisticsDto.CountResponse(UNKNOWN, unknown));
        }
    }
}
