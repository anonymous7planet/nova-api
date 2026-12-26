package com.nova.anonymousplanet.auth.member.service;

import com.nova.anonymousplanet.auth.member.constant.FriendRequestStatusCode;
import com.nova.anonymousplanet.auth.member.dto.v1.MatchingStatisticsDto;
import com.nova.anonymousplanet.auth.member.dto.v1.MatchingWeightDto;
import com.nova.anonymousplanet.auth.member.entity.MatchingWeightEntity;
import com.nova.anonymousplanet.auth.member.repository.MatchingStatisticsRepository;
import com.nova.anonymousplanet.auth.member.repository.MatchingStatisticsRepository.DailyCount;
import com.nova.anonymousplanet.auth.member.repository.MatchingStatisticsRepository.HourlyCount;
import com.nova.anonymousplanet.auth.member.repository.MatchingStatisticsRepository.RequestCount;
import com.nova.anonymousplanet.auth.member.repository.MatchingStatisticsRepository.ScoreCount;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.service
 * fileName : MatchingStatisticsServiceTest
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 매칭 통계의 날짜·비율·점수 구간 테스트
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
class MatchingStatisticsServiceTest {

    /** 한국 시간 2026-12-25 08:30 (UTC 로는 아직 24일) */
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-24T23:30:00Z"), ZoneId.of("UTC"));
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 25);
    private static final LocalDate FROM = LocalDate.of(2026, 12, 19);
    /** 한국 19일 0시 */
    private static final LocalDateTime SINCE = LocalDateTime.of(2026, 12, 18, 15, 0);

    private final MatchingStatisticsRepository repository = mock(MatchingStatisticsRepository.class);
    private final MatchingStatisticsService service = new MatchingStatisticsService(repository, CLOCK);

    private void requests(RequestCount count) {
        when(repository.countRequests(SINCE, LocalDateTime.of(2026, 12, 17, 23, 30), FriendRequestStatusCode.PENDING,
                FriendRequestStatusCode.REJECTED, FriendRequestStatusCode.CANCELLED, FriendRequestStatusCode.ENDED)).thenReturn(count);
    }

    @Test
    @DisplayName("비율은 소수 첫째 자리까지이고, 수락률은 답을 기다리는 요청을 빼고 계산한다")
    void rates() {
        when(repository.countByScore(FROM, false)).thenReturn(List.of(new ScoreCount(80, 2L, 1L, 1L, 1L), new ScoreCount(81, 1L, 1L, 0L, 0L)));
        when(repository.countByScore(FROM, true)).thenReturn(List.of(new ScoreCount(82, 4L, 3L, 1L, 1L)));
        requests(new RequestCount(10L, 2L, 1L, 4L, 1L, 1L, 1L));

        MatchingStatisticsDto.SummaryResponse result = service.getSummary(7);

        assertThat(result.recommendations()).isEqualTo(new MatchingStatisticsDto.RecommendationResponse(3, 2, 1, 66.7, 33.3));
        assertThat(result.manualRecommendations()).isEqualTo(new MatchingStatisticsDto.RecommendationResponse(4, 3, 1, 75.0, 25.0));
        assertThat(result.friendRequests()).isEqualTo(new MatchingStatisticsDto.FriendRequestResponse(10, 2, 1, 4, 1, 1, 1, 33.3));
        assertThat(result.scores().get(8)).isEqualTo(new MatchingStatisticsDto.ScoreResponse(80, 89, 3, 1, 1));
    }

    @Test
    @DisplayName("기록이 없거나 모두 답을 기다리는 중이면 비율은 null 이다")
    void noRecords() {
        when(repository.countByScore(FROM, false)).thenReturn(List.of());
        requests(new RequestCount(3L, 0L, 0L, 3L, 0L, 0L, 0L));

        MatchingStatisticsDto.SummaryResponse result = service.getSummary(7);

        assertThat(result.recommendations().viewRate()).isNull();
        assertThat(result.recommendations().requestRate()).isNull();
        assertThat(result.friendRequests().acceptanceRate()).isNull();
        assertThat(result.scores()).hasSize(10).extracting(MatchingStatisticsDto.ScoreResponse::recommendations).containsOnly(0L);
    }

    @Test
    @DisplayName("점수 구간의 경계: 0·9 / 10 / 89 / 90·99·100")
    void scoreBoundaries() {
        requests(new RequestCount(0L, 0L, 0L, 0L, 0L, 0L, 0L));
        when(repository.countByScore(FROM, false)).thenReturn(List.of(0, 9, 10, 89, 90, 99, 100).stream()
                .map(score -> new ScoreCount(score, 1L, 0L, 0L, 0L)).toList());

        List<MatchingStatisticsDto.ScoreResponse> scores = service.getSummary(7).scores();

        assertThat(scores).extracting(MatchingStatisticsDto.ScoreResponse::recommendations)
                .containsExactly(2L, 1L, 0L, 0L, 0L, 0L, 0L, 0L, 1L, 3L);
        assertThat(scores.getLast().from()).isEqualTo(90);
        assertThat(scores.getLast().to()).isEqualTo(100);
    }

    @Test
    @DisplayName("일별 추이: 한국 시간 0시(UTC 15시)로 날짜를 나누고, 기록이 없는 날은 0이다")
    void daily() {
        LocalDate utcDay = LocalDate.of(2026, 12, 24);
        when(repository.countRecommendationsByDay(FROM)).thenReturn(List.of(new DailyCount(TODAY, 3L)));
        when(repository.countRequestsByHour(SINCE)).thenReturn(List.of(
                new HourlyCount(utcDay, 14, 1L), new HourlyCount(utcDay, 15, 2L), new HourlyCount(utcDay, 23, 4L)));
        when(repository.countFriendsByHour(SINCE)).thenReturn(List.of(new HourlyCount(LocalDate.of(2026, 12, 18), 15, 5L)));

        assertThat(service.getDaily(7)).hasSize(7)
                .startsWith(new MatchingStatisticsDto.DailyResponse(FROM, 0, 0, 5))
                .contains(new MatchingStatisticsDto.DailyResponse(TODAY.minusDays(2), 0, 0, 0))
                .endsWith(new MatchingStatisticsDto.DailyResponse(TODAY.minusDays(1), 0, 1, 0), new MatchingStatisticsDto.DailyResponse(TODAY, 3, 6, 0));
    }

    @Test
    @DisplayName("점수 비율별 결과: 비율마다 열람률·요청률·친구가 된 비율을 계산한다")
    void byWeight() {
        MatchingWeightEntity weight = MatchingWeightEntity.create(new MatchingWeightDto.UpdateRequest(25, 25, 35, 15));
        when(repository.countByWeight(FROM)).thenReturn(List.of(new MatchingStatisticsRepository.WeightCount(weight, 6L, 4L, 3L, 1L)));

        assertThat(service.getByWeight(7)).containsExactly(new MatchingStatisticsDto.WeightResponse(
                MatchingWeightDto.WeightResponse.from(weight), 6, 4, 3, 1, 66.7, 50.0, 16.7));
    }
}
