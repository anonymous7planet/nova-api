package com.nova.anonymousplanet.auth.member.service;

import com.nova.anonymousplanet.auth.exception.inquiry.GuestInquiryLookupLimitException;
import com.nova.anonymousplanet.auth.exception.inquiry.InquiryLimitException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.service
 * fileName : GuestInquiryLimiter
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 비회원 문의의 횟수 제한 (Redis). 하루 문의 수는 IP마다, 비밀번호 입력은 접수 번호마다 센다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
@Component
@RequiredArgsConstructor
public class GuestInquiryLimiter {

    static final int DAILY_LIMIT = 5;
    static final int MAX_LOOKUPS = 5;
    static final Duration LOOKUP_WINDOW = Duration.ofMinutes(10);
    static final String DAILY_KEY = "auth:guest-inquiry:daily:";
    static final String LOOKUP_KEY = "auth:guest-inquiry:lookup:";
    private static final ZoneId DAY_ZONE = ZoneId.of("Asia/Seoul");

    private final StringRedisTemplate redis;
    private final Clock clock;

    /** 같은 IP에서 하루(한국 시간) 5건을 넘으면 429 (AUTH-429-02) */
    public void checkDaily(String clientIp) {
        if (increment(DAILY_KEY + LocalDate.now(clock.withZone(DAY_ZONE)) + ":" + clientIp, Duration.ofDays(1)) > DAILY_LIMIT) {
            throw new InquiryLimitException();
        }
    }

    /**
     * 비밀번호를 비교하기 전에 센다. 10분 안에 5번 틀렸으면 429 (AUTH-429-03).
     * 없는 접수 번호도 똑같이 세서 번호가 있는지 알 수 없게 한다
     */
    public void checkLookup(String inquiryNo) {
        if (increment(LOOKUP_KEY + inquiryNo, LOOKUP_WINDOW) > MAX_LOOKUPS) {
            throw new GuestInquiryLookupLimitException();
        }
    }

    /** 비밀번호가 맞았으면 센 것을 지운다 */
    public void resetLookup(String inquiryNo) {
        redis.delete(LOOKUP_KEY + inquiryNo);
    }

    private long increment(String key, Duration ttl) {
        Long count = redis.opsForValue().increment(key);
        if (count != null && count == 1) {
            redis.expire(key, ttl);
        }
        return count == null ? 0 : count;
    }
}
