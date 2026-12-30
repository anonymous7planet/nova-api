package com.nova.anonymousplanet.member.service;

import com.nova.anonymousplanet.client.account.AccountInternalClient;
import com.nova.anonymousplanet.client.account.AccountInternalDto;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.member.repository.UserProfileRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("새 프로필의 계정 사본 맞추기 (NewProfileAccountSync)")
class NewProfileAccountSyncTest {

    private static final Instant NOW = Instant.parse("2026-12-30T00:00:00Z");

    private final AccountInternalClient accounts = mock(AccountInternalClient.class);
    private final UserProfileRepository profiles = mock(UserProfileRepository.class);
    private final NewProfileAccountSync sync = new NewProfileAccountSync(accounts, profiles, Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    @DisplayName("저장한 뒤 auth 의 지금 상태와 사는 곳을 다시 옮긴다")
    void copiesLatest() {
        when(accounts.getProfileSource(1L)).thenReturn(new AccountInternalDto.ProfileSource(1L, "u", UserStatusCode.NORMAL, null, null,
                "city", "hash", "district", null, null));
        when(accounts.getState(1L)).thenReturn(new AccountInternalDto.State(1L, "u", UserRoleCode.USER, UserStatusCode.SUSPENDED, null, null, null, null));

        sync.sync(new NewProfileAccountSync.ProfileCreated(1L));

        verify(profiles).copyStatus(1L, UserStatusCode.SUSPENDED, null, NOW);
        verify(profiles).copyAddress(1L, "city", "hash", "district", NOW);
    }

    @Test
    @DisplayName("auth 를 부르지 못해도 예외를 내지 않는다 (프로필은 이미 저장됐다)")
    void ignoresFailure() {
        when(accounts.getProfileSource(1L)).thenThrow(new IllegalStateException("auth 꺼짐"));

        assertThatCode(() -> sync.sync(new NewProfileAccountSync.ProfileCreated(1L))).doesNotThrowAnyException();
    }
}
