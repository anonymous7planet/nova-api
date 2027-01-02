package com.nova.anonymousplanet.auth.service;

import com.nova.anonymousplanet.auth.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.service
 * fileName : AccessRecorder
 * author : Jinhong Min
 * date : 2027-01-02
 * description : 토큰 재발급을 접속으로 기록한다. 한국 날짜로 하루 한 번만 쓴다. 실패해도 재발급은 된다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2027-01-02      Jinhong Min      최초 생성
 * ==============================================
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AccessRecorder {

    private static final ZoneId DAY_ZONE = ZoneId.of("Asia/Seoul");

    private final StringRedisTemplate redisTemplate;
    private final UserRepository userRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final TransactionTemplate transactionTemplate;
    private final Clock clock;

    public void record(Long userId) {
        try {
            String key = "access:" + userId + ":" + LocalDate.now(clock.withZone(DAY_ZONE));
            if (!Boolean.TRUE.equals(redisTemplate.opsForValue().setIfAbsent(key, "1", Duration.ofDays(1)))) {
                return;
            }
            try {
                transactionTemplate.executeWithoutResult(status -> userRepository.findById(userId).ifPresent(user -> {
                    LocalDateTime now = LocalDateTime.now(clock);
                    user.recordAccess(now);
                    eventPublisher.publishEvent(new AccountEvent.LoggedIn(userId, now));
                }));
            } catch (RuntimeException e) {
                redisTemplate.delete(key); // 다음 재발급 때 다시 기록한다
                throw e;
            }
        } catch (RuntimeException e) {
            log.warn("접속 기록 실패 userId={}", userId, e);
        }
    }
}
