package com.nova.anonymousplanet.auth.entity;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * UserEntity.updateLastLogin: 계정 단위 마지막 로그인 일시 (1시간 이내 재로그인은 갱신 생략)
 */
class UserEntityTest {

    @Test
    @DisplayName("마지막 로그인 기록이 없으면 지금 시각으로 저장한다")
    void firstLogin() {
        UserEntity user = UserEntity.builder().build();

        LocalDateTime before = LocalDateTime.now();
        user.updateLastLogin();

        assertNotNull(user.getLastLoginAt());
        assertFalse(user.getLastLoginAt().isBefore(before));
    }

    @Test
    @DisplayName("마지막 로그인이 1시간 이내면 DB 쓰기를 줄이기 위해 갱신하지 않는다")
    void withinOneHourSkips() {
        LocalDateTime recent = LocalDateTime.now().minusMinutes(30);
        UserEntity user = UserEntity.builder().lastLoginAt(recent).build();

        user.updateLastLogin();

        assertEquals(recent, user.getLastLoginAt());
    }

    @Test
    @DisplayName("마지막 로그인이 1시간보다 오래됐으면 지금 시각으로 갱신한다")
    void olderThanOneHourUpdates() {
        LocalDateTime old = LocalDateTime.now().minusHours(2);
        UserEntity user = UserEntity.builder().lastLoginAt(old).build();

        user.updateLastLogin();

        assertTrue(user.getLastLoginAt().isAfter(old.plusHours(1)));
    }
}
