package com.nova.anonymousplanet.member.service;

import com.nova.anonymousplanet.core.constant.GenderCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.core.constant.YesNoCode;
import com.nova.anonymousplanet.member.constant.ApplicationStageCode;
import com.nova.anonymousplanet.member.constant.ApplicationStatusCode;
import com.nova.anonymousplanet.member.dto.v1.ReviewStatisticsDto;
import com.nova.anonymousplanet.member.repository.MemberApplicationRepository;
import com.nova.anonymousplanet.member.repository.ReviewStatisticsRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.*;
import java.util.*;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.service
 * fileName : ReviewStatisticsService
 * author : Jinhong Min
 * date : 2027-01-02
 * description : 친구찾기·심사 통계 (F-30). 5명보다 적은 값은 누구에게도 주지 않는다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2027-01-02      Jinhong Min      최초 생성
 * ==============================================
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReviewStatisticsService {

    private static final long SMALL = 5;
    private static final int ACTIVE_DAYS = 30;
    private static final ZoneId DAY_ZONE = ZoneId.of("Asia/Seoul");
    private static final List<ApplicationStatusCode> WAITING = List.of(ApplicationStatusCode.WAITING, ApplicationStatusCode.ESCALATED);

    private final ReviewStatisticsRepository reviewStatisticsRepository;
    private final MemberApplicationRepository applicationRepository;
    private final Clock clock;

    public ReviewStatisticsDto.FriendResponse getFriend() {
        List<ReviewStatisticsRepository.Active> actives = reviewStatisticsRepository.findActiveFriendMembers(
                UserStatusCode.NORMAL, YesNoCode.YES, LocalDateTime.now(clock).minusDays(ACTIVE_DAYS));
        LocalDate today = LocalDate.now(clock.withZone(DAY_ZONE));
        Map<String, Long> genders = new LinkedHashMap<>();
        for (GenderCode gender : GenderCode.values()) {
            genders.put(gender.getCode(), 0L);
        }
        Map<String, Long> ages = new LinkedHashMap<>();
        List.of("UNDER_20", "20S", "30S", "40S", "50S", "OVER_60").forEach(group -> ages.put(group, 0L));
        for (ReviewStatisticsRepository.Active active : actives) {
            if (active.gender() != null) {
                genders.merge(active.gender().getCode(), 1L, Long::sum);
            }
            if (active.birthDate() != null) {
                int age = Period.between(active.birthDate(), today).getYears();
                ages.merge(age < 20 ? "UNDER_20" : age >= 60 ? "OVER_60" : (age / 10 * 10) + "S", 1L, Long::sum);
            }
        }
        return new ReviewStatisticsDto.FriendResponse(mask(actives.size()), counts(genders), counts(ages),
                mask(reviewStatisticsRepository.countInactiveEnded()));
    }

    /** 오늘까지 days 일 동안 결정한 신청. 대기·초과는 지금 기준이다 */
    public List<ReviewStatisticsDto.StageResponse> getReviews(int days) {
        LocalDateTime now = LocalDateTime.now(clock);
        LocalDateTime since = LocalDate.now(clock.withZone(DAY_ZONE)).minusDays(days - 1L)
                .atStartOfDay(DAY_ZONE).withZoneSameInstant(clock.getZone()).toLocalDateTime();
        List<ReviewStatisticsRepository.Decision> decisions = reviewStatisticsRepository.findDecisions(
                List.of(ApplicationStatusCode.APPROVED, ApplicationStatusCode.REJECTED), since);
        return Arrays.stream(ApplicationStageCode.values()).map(stage -> stage(stage, decisions, now)).toList();
    }

    private ReviewStatisticsDto.StageResponse stage(ApplicationStageCode stage, List<ReviewStatisticsRepository.Decision> all, LocalDateTime now) {
        List<ReviewStatisticsRepository.Decision> decisions = all.stream().filter(d -> d.stage() == stage).toList();
        long approved = decisions.stream().filter(d -> d.status() == ApplicationStatusCode.APPROVED).count();
        long rejected = decisions.size() - approved;
        boolean enough = decisions.size() >= SMALL;
        Map<String, Long> categories = new TreeMap<>();
        decisions.stream().filter(d -> d.category() != null).forEach(d -> categories.merge(d.category().getCode(), 1L, Long::sum));
        return new ReviewStatisticsDto.StageResponse(stage, mask(approved), mask(rejected),
                // 한쪽이 가려지면 비율로 짐작할 수 있어 함께 가린다
                mask(approved) != null && mask(rejected) != null ? MatchingStatisticsService.rate(approved, decisions.size()) : null,
                enough ? Math.round(decisions.stream().mapToLong(d -> Duration.between(d.appliedAt(), d.decidedAt()).toMinutes()).average().orElse(0) / 6.0) / 10.0 : null,
                counts(categories),
                mask(applicationRepository.countByStageAndStatusIn(stage, WAITING)),
                mask(applicationRepository.countByStageAndStatusInAndCreatedAtBefore(stage, WAITING,
                        now.minusHours(stage == ApplicationStageCode.MATCH ? 72 : 24))));
    }

    private static List<ReviewStatisticsDto.Count> counts(Map<String, Long> counts) {
        return counts.entrySet().stream().map(e -> new ReviewStatisticsDto.Count(e.getKey(), mask(e.getValue()))).toList();
    }

    private static Long mask(long count) {
        return count < SMALL ? null : count;
    }
}
