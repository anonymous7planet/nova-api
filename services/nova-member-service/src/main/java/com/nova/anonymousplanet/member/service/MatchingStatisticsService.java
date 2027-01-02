package com.nova.anonymousplanet.member.service;

import com.nova.anonymousplanet.sample.constant.ServiceModeCode;
import com.nova.anonymousplanet.member.constant.FriendRequestStatusCode;
import com.nova.anonymousplanet.member.dto.v1.MatchingStatisticsDto;
import com.nova.anonymousplanet.member.dto.v1.MatchingWeightDto;
import com.nova.anonymousplanet.member.entity.FriendRequestEntity;
import com.nova.anonymousplanet.member.repository.MatchingStatisticsRepository;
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
import java.util.function.ToLongFunction;
import java.util.stream.Collectors;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.service
 * fileName : MatchingStatisticsService
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 매칭 통계. 하루는 한국 시간 0시부터다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MatchingStatisticsService {

    private static final ZoneId DAY_ZONE = ZoneId.of("Asia/Seoul");
    private static final int SCORE_STEP = 10;
    private static final int MAX_SCORE = 100;

    private final MatchingStatisticsRepository matchingStatisticsRepository;
    private final Clock clock;

    /** 오늘까지 days 일의 매칭 현황 */
    public MatchingStatisticsDto.SummaryResponse getSummary(int days) {
        return getSummary(days, null);
    }

    /** service 가 있으면 그 서비스(소개팅·맞선)의 것만 센다 */
    public MatchingStatisticsDto.SummaryResponse getSummary(int days, ServiceModeCode service) {
        LocalDate from = from(days);
        List<MatchingStatisticsRepository.ScoreCount> scores = matchingStatisticsRepository.countByScore(from, false, service);

        MatchingStatisticsRepository.RequestCount requests = matchingStatisticsRepository.countRequests(
                startOf(from), LocalDateTime.now(clock).minusDays(FriendRequestEntity.VALID_DAYS),
                FriendRequestStatusCode.PENDING, FriendRequestStatusCode.REJECTED, FriendRequestStatusCode.CANCELLED, FriendRequestStatusCode.ENDED, service);

        return new MatchingStatisticsDto.SummaryResponse(
                toRecommendation(scores), toRecommendation(matchingStatisticsRepository.countByScore(from, true, service)),
                new MatchingStatisticsDto.FriendRequestResponse(requests.total(), requests.accepted(), requests.rejected(), requests.pending(),
                        requests.expired(), requests.cancelled(), requests.separated(),
                        rate(requests.accepted(), requests.total() - requests.pending())),
                scoreGroups(scores));
    }

    private static MatchingStatisticsDto.RecommendationResponse toRecommendation(List<MatchingStatisticsRepository.ScoreCount> scores) {
        long total = sum(scores, MatchingStatisticsRepository.ScoreCount::recommendations);
        long viewed = sum(scores, MatchingStatisticsRepository.ScoreCount::viewed);
        long requested = sum(scores, MatchingStatisticsRepository.ScoreCount::requests);
        return new MatchingStatisticsDto.RecommendationResponse(total, viewed, requested, rate(viewed, total), rate(requested, total));
    }

    /** 오늘까지 days 일의 날짜별 수. 오래된 날부터이고, 기록이 없는 날은 0이다 */
    public List<MatchingStatisticsDto.DailyResponse> getDaily(int days) {
        return getDaily(days, null);
    }

    /** service 가 있으면 그 서비스(소개팅·맞선)의 것만 센다 */
    public List<MatchingStatisticsDto.DailyResponse> getDaily(int days, ServiceModeCode service) {
        LocalDate from = from(days);
        LocalDateTime since = startOf(from);
        Map<LocalDate, Long> recommendations = matchingStatisticsRepository.countRecommendationsByDay(from, service).stream()
                .collect(Collectors.toMap(MatchingStatisticsRepository.DailyCount::date, MatchingStatisticsRepository.DailyCount::count));
        Map<LocalDate, Long> requests = byKoreanDay(matchingStatisticsRepository.countRequestsByHour(since, service));
        Map<LocalDate, Long> friends = byKoreanDay(matchingStatisticsRepository.countFriendsByHour(since, service));
        return from.datesUntil(from.plusDays(days))
                .map(date -> new MatchingStatisticsDto.DailyResponse(date,
                        recommendations.getOrDefault(date, 0L), requests.getOrDefault(date, 0L), friends.getOrDefault(date, 0L)))
                .toList();
    }

    /** 오늘까지 days 일의 소개를 점수 비율별로 센다. 비율을 바꾸기 전과 후를 비교할 때 쓴다 */
    public List<MatchingStatisticsDto.WeightResponse> getByWeight(int days) {
        return getByWeight(days, null);
    }

    /** service 가 있으면 그 서비스(소개팅·맞선)의 것만 센다 */
    public List<MatchingStatisticsDto.WeightResponse> getByWeight(int days, ServiceModeCode service) {
        return matchingStatisticsRepository.countByWeight(from(days), service).stream()
                .map(row -> new MatchingStatisticsDto.WeightResponse(MatchingWeightDto.WeightResponse.from(row.weight()),
                        row.recommendations(), row.viewed(), row.requests(), row.friends(),
                        rate(row.viewed(), row.recommendations()), rate(row.requests(), row.recommendations()), rate(row.friends(), row.recommendations())))
                .toList();
    }

    private LocalDate from(int days) {
        return LocalDate.now(clock.withZone(DAY_ZONE)).minusDays(days - 1L);
    }

    /** 한국 날짜가 시작하는 시각. 요청·수락 일시는 서버 시간대로 저장된다 */
    private LocalDateTime startOf(LocalDate koreanDate) {
        return koreanDate.atStartOfDay(DAY_ZONE).withZoneSameInstant(clock.getZone()).toLocalDateTime();
    }

    private Map<LocalDate, Long> byKoreanDay(List<MatchingStatisticsRepository.HourlyCount> rows) {
        Map<LocalDate, Long> counts = new HashMap<>();
        rows.forEach(row -> counts.merge(
                row.date().atTime(row.hour(), 0).atZone(clock.getZone()).withZoneSameInstant(DAY_ZONE).toLocalDate(), row.count(), Long::sum));
        return counts;
    }

    /** 0~9, 10~19, … 90~100. 100점은 마지막 구간에 넣는다 */
    private static List<MatchingStatisticsDto.ScoreResponse> scoreGroups(List<MatchingStatisticsRepository.ScoreCount> scores) {
        List<MatchingStatisticsDto.ScoreResponse> groups = new ArrayList<>();
        for (int from = 0; from < MAX_SCORE; from += SCORE_STEP) {
            int low = from;
            int high = from + SCORE_STEP == MAX_SCORE ? MAX_SCORE : from + SCORE_STEP - 1;
            List<MatchingStatisticsRepository.ScoreCount> rows = scores.stream().filter(row -> row.score() >= low && row.score() <= high).toList();
            groups.add(new MatchingStatisticsDto.ScoreResponse(low, high, sum(rows, MatchingStatisticsRepository.ScoreCount::recommendations),
                    sum(rows, MatchingStatisticsRepository.ScoreCount::requests), sum(rows, MatchingStatisticsRepository.ScoreCount::friends)));
        }
        return groups;
    }

    private static long sum(List<MatchingStatisticsRepository.ScoreCount> rows, ToLongFunction<MatchingStatisticsRepository.ScoreCount> field) {
        return rows.stream().mapToLong(field).sum();
    }

    /** 소수 첫째 자리까지의 퍼센트. 나눌 수가 없으면 null */
    static Double rate(long part, long whole) {
        return whole == 0 ? null : Math.round(part * 1000.0 / whole) / 10.0;
    }
}
