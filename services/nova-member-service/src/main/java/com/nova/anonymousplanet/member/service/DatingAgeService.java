package com.nova.anonymousplanet.member.service;

import com.nova.anonymousplanet.member.configuration.ServiceModeProperties;
import com.nova.anonymousplanet.member.constant.NotificationTypeCode;
import com.nova.anonymousplanet.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.member.repository.UserProfileRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.service
 * fileName : DatingAgeService
 * author : Jinhong Min
 * date : 2027-01-02
 * description : 만 30세에 매달 소개팅 종료를 안내하고, 만 31세가 되면 소개팅을 끝낸다. 맞선으로 자동으로 옮기지 않는다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2027-01-02      Jinhong Min      최초 생성
 * ==============================================
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DatingAgeService {

    private static final ZoneId DAY_ZONE = ZoneId.of("Asia/Seoul");

    private final ServiceModeProperties properties;
    private final UserProfileRepository userProfileRepository;
    private final NotificationService notificationService;
    private final ServiceModeService serviceModeService;
    private final Clock clock;

    /** 서버가 시작될 때도 해서 멈춰 있던 날을 채운다 */
    @Scheduled(cron = "0 1 0 * * *", zone = "Asia/Seoul")
    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void endByAge() {
        List<UserProfileEntity> ended = userProfileRepository.findDatingBornUntil(today().minusYears(properties.matchOnlyFrom()));
        for (UserProfileEntity profile : ended) {
            profile.stopDating(LocalDateTime.now(clock));
            notificationService.notify(profile.getId(), NotificationTypeCode.DATING_AGE_ENDED, null, null, null);
        }
        if (!ended.isEmpty()) {
            log.info("나이가 되어 소개팅 종료 count={}", ended.size());
        }
        userProfileRepository.flush();
        serviceModeService.moveByAge();
    }

    /** 만 30세(맞선만 되는 나이 한 해 전) 소개팅 회원에게 매달 1일 알린다 */
    @Scheduled(cron = "0 0 10 1 * *", zone = "Asia/Seoul")
    @Transactional
    public void noticeEnding() {
        LocalDate today = today();
        userProfileRepository.findDatingBornBetween(today.minusYears(properties.matchOnlyFrom()), today.minusYears(properties.matchOnlyFrom() - 1))
                .forEach(profile -> notificationService.notify(profile.getId(), NotificationTypeCode.DATING_ENDING_SOON, null, null, null));
    }

    private LocalDate today() {
        return LocalDate.now(clock.withZone(DAY_ZONE));
    }
}
