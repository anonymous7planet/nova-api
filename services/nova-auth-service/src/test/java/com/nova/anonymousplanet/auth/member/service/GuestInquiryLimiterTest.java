package com.nova.anonymousplanet.auth.member.service;

import com.nova.anonymousplanet.auth.configuration.properties.GuestInquiryProperties;
import com.nova.anonymousplanet.auth.exception.inquiry.GuestInquiryLookupLimitException;
import com.nova.anonymousplanet.auth.exception.inquiry.InquiryLimitException;
import com.nova.anonymousplanet.auth.member.repository.GuestInquiryRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.Period;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.service
 * fileName : GuestInquiryLimiterTest
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 비회원 문의의 횟수 제한과 자동 삭제
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
class GuestInquiryLimiterTest {

    /** 한국 시간으로 2026-12-26 00:30 */
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-25T15:30:00Z"), ZoneOffset.UTC);

    private final StringRedisTemplate redis = mock(StringRedisTemplate.class);
    @SuppressWarnings("unchecked")
    private final ValueOperations<String, String> values = mock(ValueOperations.class);
    private final GuestInquiryLimiter limiter = new GuestInquiryLimiter(redis, CLOCK);

    private void count(String key, Long first, Long... next) {
        when(redis.opsForValue()).thenReturn(values);
        when(values.increment(key)).thenReturn(first, next);
    }

    @Test
    @DisplayName("하루 문의: IP마다 한국 날짜로 5건까지이고 6번째는 429. 처음 셀 때 하루 뒤 지워지게 한다")
    void daily() {
        String key = "auth:guest-inquiry:daily:2026-12-26:1.2.3.4";
        count(key, 1L, 5L, 6L);
        limiter.checkDaily("1.2.3.4");
        verify(redis).expire(key, Duration.ofDays(1));
        assertThatCode(() -> limiter.checkDaily("1.2.3.4")).doesNotThrowAnyException();
        assertThatThrownBy(() -> limiter.checkDaily("1.2.3.4")).isInstanceOf(InquiryLimitException.class);
    }

    @Test
    @DisplayName("비밀번호 입력: 접수 번호마다 10분에 5번까지이고 6번째는 429. 맞으면 처음부터 다시 센다")
    void lookup() {
        String key = "auth:guest-inquiry:lookup:NO";
        count(key, 1L, 5L, 6L);
        limiter.checkLookup("NO");
        verify(redis).expire(key, Duration.ofMinutes(10));
        assertThatCode(() -> limiter.checkLookup("NO")).doesNotThrowAnyException();
        assertThatThrownBy(() -> limiter.checkLookup("NO")).isInstanceOf(GuestInquiryLookupLimitException.class);
        limiter.resetLookup("NO");
        verify(redis).delete(key);
    }

    @Test
    @DisplayName("자동 삭제: 정한 기간이 지난 것만 지우고, 기간을 비우면 지우지 않으며, 30일보다 짧으면 시작하지 않는다")
    void purge() {
        GuestInquiryRepository inquiries = mock(GuestInquiryRepository.class);
        new GuestInquiryCleaner(inquiries, new GuestInquiryProperties(null), CLOCK).deleteExpired();
        verify(inquiries, never()).deleteAnsweredBefore(any());

        new GuestInquiryCleaner(inquiries, new GuestInquiryProperties(Period.ofYears(1)), CLOCK).deleteExpired();
        verify(inquiries).deleteAnsweredBefore(LocalDateTime.of(2025, 12, 25, 15, 30));

        assertThat(new GuestInquiryProperties(Period.ofDays(30)).purgeAfter()).isEqualTo(Period.ofDays(30));
        assertThatThrownBy(() -> new GuestInquiryProperties(Period.ofDays(29))).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("nova.auth.guest-inquiry.purge-after");
    }
}
