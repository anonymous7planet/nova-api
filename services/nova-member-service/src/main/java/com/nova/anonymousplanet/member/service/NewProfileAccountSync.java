package com.nova.anonymousplanet.member.service;

import com.nova.anonymousplanet.client.account.AccountInternalClient;
import com.nova.anonymousplanet.client.account.AccountInternalDto;
import com.nova.anonymousplanet.member.repository.UserProfileRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionalEventListener;

import java.time.Clock;
import java.time.Instant;

/**
 * 프로필을 만드는 동안 온 계정 변경 알림은 고칠 줄이 없어 그냥 지나간다.
 * 그래서 저장이 끝난 뒤에 auth 에서 한 번 더 읽어 사본을 맞춘다. 그 뒤에 바뀐 것은 알림이 고친다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class NewProfileAccountSync {

    /** 프로필을 새로 만들었다 */
    public record ProfileCreated(Long userId) {
    }

    private final AccountInternalClient accountClient;
    private final UserProfileRepository userProfileRepository;
    private final Clock clock;

    @TransactionalEventListener
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void sync(ProfileCreated event) {
        try {
            Instant readAt = clock.instant(); // 이 시각 뒤에 바뀐 알림은 계속 반영된다
            AccountInternalDto.ProfileSource account = accountClient.getProfileSource(event.userId());
            AccountInternalDto.State state = accountClient.getState(event.userId());
            userProfileRepository.copyStatus(event.userId(), state.status(), state.withdrawnAt(), readAt);
            userProfileRepository.copyAddress(event.userId(), account.city(), account.cityHash(), account.district(), readAt);
            if (account.lastLoginAt() != null) {
                userProfileRepository.copyLastLogin(event.userId(), account.lastLoginAt());
            }
        } catch (RuntimeException e) { // 프로필은 이미 저장됐으므로 요청은 성공으로 둔다
            log.warn("새 프로필의 계정 사본을 다시 맞추지 못함 userId={}", event.userId(), e);
        }
    }
}
