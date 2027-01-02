package com.nova.anonymousplanet.auth.service;

import com.nova.anonymousplanet.auth.entity.UserEntity;
import com.nova.anonymousplanet.auth.repository.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.function.Consumer;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.service
 * fileName : AccessRecorderTest
 * author : Jinhong Min
 * date : 2027-01-02
 * description : 토큰 재발급 접속 기록
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2027-01-02      Jinhong Min      최초 생성
 * ==============================================
 */
class AccessRecorderTest {

    private final StringRedisTemplate redis = mock(StringRedisTemplate.class);
    @SuppressWarnings("unchecked")
    private final ValueOperations<String, String> values = mock(ValueOperations.class);
    private final UserRepository users = mock(UserRepository.class);
    private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
    private final TransactionTemplate transaction = mock(TransactionTemplate.class);
    private final AccessRecorder recorder = new AccessRecorder(redis, users, events, transaction,
            Clock.fixed(Instant.parse("2027-01-01T16:00:00Z"), ZoneOffset.UTC));

    @Test
    @DisplayName("한국 날짜로 하루에 처음 한 번만 기록하고 회원 서비스에 알린다")
    void oncePerDay() {
        when(redis.opsForValue()).thenReturn(values);
        when(values.setIfAbsent(eq("access:1:2027-01-02"), any(), any(java.time.Duration.class))).thenReturn(true, false);
        doAnswer(call -> {
            call.<Consumer<Object>>getArgument(0).accept(null);
            return null;
        }).when(transaction).executeWithoutResult(any());
        when(users.findById(1L)).thenReturn(Optional.of(mock(UserEntity.class)));

        recorder.record(1L);
        recorder.record(1L);

        verify(users, times(1)).findById(1L);
        verify(events, times(1)).publishEvent(any(Object.class));
    }

    @Test
    @DisplayName("Redis 가 안 되어도 예외를 내지 않는다")
    void failureIsIgnored() {
        when(redis.opsForValue()).thenThrow(new IllegalStateException("down"));

        recorder.record(1L);

        verifyNoInteractions(users, events);
    }
}
