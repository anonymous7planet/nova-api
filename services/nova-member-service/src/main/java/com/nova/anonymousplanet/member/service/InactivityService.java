package com.nova.anonymousplanet.member.service;

import com.nova.anonymousplanet.member.constant.NotificationTypeCode;
import com.nova.anonymousplanet.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.member.repository.UserProfileRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.service
 * fileName : InactivityService
 * author : Jinhong Min
 * date : 2027-01-02
 * description : 미접속 회원 정리 (F-24). 5·7·23일에 안내하고 30일에 소개팅·맞선을 끝내거나 휴면으로 둔다. 23일 안내를 보내고 7일이 지나야 끝낸다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2027-01-02      Jinhong Min      최초 생성
 * ==============================================
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class InactivityService {

    private final UserProfileRepository userProfileRepository;
    private final NotificationService notificationService;
    private final TransactionTemplate transactionTemplate;
    private final Clock clock;

    @Scheduled(cron = "0 0 10 * * *", zone = "Asia/Seoul")
    public void run() {
        for (Long userId : userProfileRepository.findInactive(LocalDateTime.now(clock).minusDays(5))) {
            try {
                transactionTemplate.executeWithoutResult(status ->
                        userProfileRepository.findForUpdate(userId).ifPresent(this::handle));
            } catch (RuntimeException e) {
                log.warn("미접속 처리 실패 userId={}", userId, e);
            }
        }
    }

    private void handle(UserProfileEntity profile) {
        LocalDateTime now = LocalDateTime.now(clock);
        long days = Duration.between(profile.getLastAccessAt(), now).toDays();
        int sent = profile.getInactiveNoticeDay();
        if (sent == 23) {
            // 매일 같은 시각에 돌므로 몇 분의 차이는 봐준다
            if (days >= 30 && !profile.getInactiveWarnedAt().isAfter(now.minusDays(7).plusHours(1))) {
                profile.expireInactive(now);
                notice(profile, 30);
            }
        } else if (days >= 23) {
            profile.noticedInactive(23, now);
            notice(profile, 23);
        } else if (days >= 7 && sent < 7 && profile.isDatingEnabled()) {
            profile.noticedInactive(7, now);
            notice(profile, 7);
        } else if (days >= 5 && sent < 5 && profile.isDatingEnabled()) {
            profile.noticedInactive(5, now);
            notice(profile, 5);
        }
    }

    private void notice(UserProfileEntity profile, long day) {
        notificationService.notify(profile.getId(), NotificationTypeCode.INACTIVITY, null, null, day);
    }
}
