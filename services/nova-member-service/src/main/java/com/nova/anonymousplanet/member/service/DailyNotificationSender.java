package com.nova.anonymousplanet.member.service;


import com.nova.anonymousplanet.member.constant.MemberModeCode;
import com.nova.anonymousplanet.member.constant.NotificationTypeCode;
import com.nova.anonymousplanet.member.repository.DailyNotificationRepository;
import com.nova.anonymousplanet.member.repository.UserNotificationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Limit;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.function.BiFunction;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.service
 * fileName : DailyNotificationSender
 * author : Jinhong Min
 * date : 2027-01-01
 * description : 하루 한 번 보내는 알림. 밤 9시부터 아침 8시 사이에는 보내지 않는다. 서버가 여러 대여도 한 대만 보낸다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2027-01-01      Jinhong Min      최초 생성
 * ==============================================
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DailyNotificationSender {

    private static final ZoneId DAY_ZONE = ZoneId.of("Asia/Seoul");
    /** 한 번에 알리는 회원 수 */
    private static final int BATCH = 500;

    private final DailyNotificationRepository dailyNotificationRepository;
    private final UserNotificationRepository userNotificationRepository;
    private final NotificationService notificationService;
    private final StringRedisTemplate redisTemplate;
    private final TransactionTemplate transactionTemplate;
    private final Clock clock;

    @Scheduled(cron = "0 0 9 * * *", zone = "Asia/Seoul")
    public void sendRecommendations() {
        send(NotificationTypeCode.TODAY_RECOMMENDATION, (afterId, size) -> dailyNotificationRepository.findRecommendationTargets(afterId, size));
    }

    /** 설문이 열리는 시각 */
    @Scheduled(cron = "0 0 13 * * *", zone = "Asia/Seoul")
    public void sendSurveys() {
        LocalDate askedBefore = LocalDate.now(clock.withZone(DAY_ZONE)).minusYears(1);
        send(NotificationTypeCode.TODAY_SURVEY, (afterId, size) -> dailyNotificationRepository.findSurveyTargets(askedBefore, afterId, size));
    }

    /** 지난 날의 알림은 지우고 새로 만든다 */
    private void send(NotificationTypeCode type, BiFunction<Long, Limit, List<Long>> targets) {
        String key = "notification:daily:" + type.getCode() + ":" + LocalDate.now(clock.withZone(DAY_ZONE));
        if (!Boolean.TRUE.equals(redisTemplate.opsForValue().setIfAbsent(key, LocalDateTime.now(clock).toString(), Duration.ofDays(1)))) {
            return;
        }
        long afterId = 0;
        long total = 0;
        List<Long> userIds;
        do {
            userIds = targets.apply(afterId, Limit.of(BATCH));
            if (userIds.isEmpty()) {
                break;
            }
            // 조건 조회(exists 여러 개)가 MySQL 에서 가끔 같은 회원을 여러 줄로 돌려준다
            List<Long> batch = userIds.stream().distinct().toList();
            transactionTemplate.executeWithoutResult(status -> {
                userNotificationRepository.deleteType(batch, type);
                batch.forEach(userId -> notificationService.notify(userId, type, MemberModeCode.DATING, null, null));
            });
            total += batch.size();
            afterId = batch.getLast();
        } while (userIds.size() == BATCH);
        log.info("하루 알림 type={}, count={}", type, total);
    }
}
