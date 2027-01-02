package com.nova.anonymousplanet.member.service;

import com.nova.anonymousplanet.member.dto.v1.MemberStatisticsDto.CountResponse;
import com.nova.anonymousplanet.member.dto.v1.MemberStatisticsDto.DailySignupResponse;
import com.nova.anonymousplanet.member.dto.v1.MemberStatisticsDto.MembersResponse;
import com.nova.anonymousplanet.member.repository.MemberStatisticsRepository;
import com.nova.anonymousplanet.member.repository.MemberStatisticsRepository.GenderCount;
import com.nova.anonymousplanet.member.repository.MemberStatisticsRepository.HourlySignup;
import com.nova.anonymousplanet.member.repository.MemberStatisticsRepository.ServiceModeCount;
import com.nova.anonymousplanet.member.repository.MemberStatisticsRepository.Totals;
import com.nova.anonymousplanet.core.constant.GenderCode;
import com.nova.anonymousplanet.sample.constant.ServiceModeCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import static com.nova.anonymousplanet.core.constant.UserStatusCode.SUSPENDED;
import static com.nova.anonymousplanet.core.constant.UserStatusCode.WITHDRAWN;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 회원 통계: 한국 날짜로 묶기, 없는 항목은 0, 연령대 나누기, 값이 없는 회원 */
class MemberStatisticsServiceTest {

    /** 한국 시간 2026-12-24 08:30 (UTC 로는 아직 23일) */
    private static final Instant NOW = Instant.parse("2026-12-23T23:30:00Z");
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 24);

    private final MemberStatisticsRepository repository = mock(MemberStatisticsRepository.class);

    private MemberStatisticsService service(String serverZone) {
        return new MemberStatisticsService(repository, Clock.fixed(NOW, ZoneId.of(serverZone)));
    }

    private void totals(Totals totals) {
        when(repository.countTotals(any(), any(), any(), any(), any(), any(), any(), any())).thenReturn(totals);
    }

    @Test
    @DisplayName("현황: 연령대는 누적 값을 나눠 채우고, 회원이 없는 항목도 0으로 넣는다")
    void members() {
        totals(new Totals(10L, 1L, 4L, 1L, 4L, 7L, 8L, 8L, 10L));
        when(repository.countByGender(WITHDRAWN)).thenReturn(List.of(new GenderCount(GenderCode.FEMALE, 10L)));
        when(repository.countByServiceMode(WITHDRAWN)).thenReturn(List.of(new ServiceModeCount(ServiceModeCode.DATE, 10L)));

        MembersResponse result = service("UTC").getMembers();

        assertThat(result.totalMembers()).isEqualTo(10);
        assertThat(result.suspendedMembers()).isEqualTo(1);
        assertThat(result.recentLoginMembers()).isEqualTo(4);
        assertThat(result.genders()).containsExactly(count("M", 0), count("F", 10), count("O", 0));
        assertThat(result.ageGroups()).containsExactly(count("UNDER_20", 1), count("20S", 3), count("30S", 3),
                count("40S", 1), count("50S", 0), count("OVER_60", 2));
        assertThat(result.serviceModes()).containsExactly(count("NONE", 0), count("DATE", 10), count("MATCH_PENDING", 0), count("MATCH", 0));
        // 나이는 한국 날짜, 최근 로그인은 저장된 값과 같은 서버 시간대로 비교한다
        verify(repository).countTotals(WITHDRAWN, SUSPENDED, LocalDateTime.of(2026, 12, 16, 23, 30),
                TODAY.minusYears(20), TODAY.minusYears(30), TODAY.minusYears(40), TODAY.minusYears(50), TODAY.minusYears(60));
    }

    @Test
    @DisplayName("현황: 성별·생년월일이 없는 회원은 끝에 UNKNOWN으로 넣어 합계가 맞는다")
    void unknown() {
        totals(new Totals(3L, 0L, 0L, 0L, 2L, 2L, 2L, 2L, 2L));
        when(repository.countByGender(WITHDRAWN)).thenReturn(List.of(new GenderCount(GenderCode.MALE, 2L), new GenderCount(null, 1L)));

        MembersResponse result = service("UTC").getMembers();

        assertThat(result.genders()).containsExactly(count("M", 2), count("F", 0), count("O", 0), count("UNKNOWN", 1));
        assertThat(result.ageGroups()).endsWith(count("UNKNOWN", 1));
        assertThat(result.ageGroups()).extracting(CountResponse::count).satisfies(counts ->
                assertThat(counts.stream().mapToLong(Long::longValue).sum()).isEqualTo(3));
    }

    @Test
    @DisplayName("가입자: 서버가 UTC여도 한국 시간 0시(UTC 15시)를 기준으로 오늘과 어제를 나눈다")
    void koreanDay() {
        totals(new Totals(0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L));
        LocalDate utcDay = LocalDate.of(2026, 12, 23);
        when(repository.countSignupsByHour(LocalDateTime.of(2026, 12, 22, 15, 0))).thenReturn(List.of(
                new HourlySignup(utcDay.minusDays(1), 15, 1L), // 한국 23일 0시
                new HourlySignup(utcDay, 14, 2L),              // 한국 23일 23시
                new HourlySignup(utcDay, 15, 4L),              // 한국 24일 0시
                new HourlySignup(utcDay, 23, 8L)));            // 한국 24일 8시

        MembersResponse result = service("UTC").getMembers();

        assertThat(result.yesterdaySignups()).isEqualTo(3);
        assertThat(result.todaySignups()).isEqualTo(12);
    }

    @Test
    @DisplayName("일별 추이: 오늘을 포함한 7일을 오래된 날부터 돌려주고, 가입자가 없는 날은 0이다")
    void daily() {
        when(repository.countSignupsByHour(LocalDateTime.of(2026, 12, 18, 0, 0))).thenReturn(List.of(
                new HourlySignup(LocalDate.of(2026, 12, 18), 0, 1L), new HourlySignup(TODAY, 8, 2L)));

        List<DailySignupResponse> result = service("Asia/Seoul").getDailySignups(7);

        assertThat(result).hasSize(7).startsWith(new DailySignupResponse(LocalDate.of(2026, 12, 18), 1L))
                .endsWith(new DailySignupResponse(TODAY, 2L));
        assertThat(result.subList(1, 6)).extracting(DailySignupResponse::count).containsOnly(0L);
    }

    @Test
    @DisplayName("분석가에게는 5명보다 적은 수를 주지 않고, 다른 관리자에게는 그대로 준다")
    void maskForAnalyst() {
        totals(new Totals(10L, 4L, 5L, 10L, 10L, 10L, 10L, 10L, 10L));
        when(repository.countByGender(WITHDRAWN)).thenReturn(List.of(new GenderCount(GenderCode.MALE, 6L), new GenderCount(GenderCode.FEMALE, 4L)));
        MemberStatisticsService service = service("UTC");

        MembersResponse analyst = service.getMembers(com.nova.anonymousplanet.core.constant.UserRoleCode.ANALYST);

        assertThat(analyst.suspendedMembers()).isNull();
        assertThat(analyst.recentLoginMembers()).isEqualTo(5L);
        assertThat(analyst.genders()).startsWith(count("M", 6), new CountResponse("F", null));
        assertThat(service.getDailySignups(7, com.nova.anonymousplanet.core.constant.UserRoleCode.ANALYST))
                .extracting(DailySignupResponse::count).containsOnlyNulls();
        assertThat(service.getMembers(com.nova.anonymousplanet.core.constant.UserRoleCode.MANAGER).suspendedMembers()).isEqualTo(4L);
    }

    private static CountResponse count(String code, long count) {
        return new CountResponse(code, count);
    }
}
