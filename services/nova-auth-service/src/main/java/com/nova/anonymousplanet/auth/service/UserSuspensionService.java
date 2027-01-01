package com.nova.anonymousplanet.auth.service;

import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import com.nova.anonymousplanet.auth.entity.UserEntity;
import com.nova.anonymousplanet.auth.repository.UserRepository;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.service
 * fileName : UserSuspensionService
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 일반 회원 이용 정지·해제. 관리자 이상(SYSTEM·ADMIN)만 할 수 있다. 관리자 계정은 AdminAccountService 가 맡는다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserSuspensionService {

    private final UserStatusHistoryService statusHistory;
    private final UserRepository userRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;

    /** 기간이 끝난 정지를 매시간 푼다. 그 전에 로그인하면 로그인할 때 바로 풀린다 */
    @Scheduled(cron = "0 10 * * * *")
    @Transactional
    public void releaseExpired() {
        List<UserEntity> expired = userRepository.findExpiredSuspensions(UserStatusCode.SUSPENDED, LocalDateTime.now(clock));
        expired.forEach(user -> {
            user.resume();
            statusHistory.record(user, UserStatusCode.SUSPENDED, null);
            publishStatus(user);
        });
        if (!expired.isEmpty()) {
            log.info("기간이 끝난 이용 정지 해제 count={}", expired.size());
        }
    }

    private void publishStatus(UserEntity user) {
        eventPublisher.publishEvent(new AccountEvent.StatusChanged(user.getId(), user.getStatus(), user.getWithdrawnAt()));
    }
}
