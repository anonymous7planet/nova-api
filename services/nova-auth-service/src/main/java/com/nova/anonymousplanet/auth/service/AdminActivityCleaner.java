package com.nova.anonymousplanet.auth.service;

import com.nova.anonymousplanet.auth.configuration.properties.AdminActivityProperties;
import com.nova.anonymousplanet.auth.repository.AdminActivityLogRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDateTime;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.service
 * fileName : AdminActivityCleaner
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 보관 기간이 지난 관리자 활동 기록을 매일 지운다. 서버가 여러 대여도 같은 기록을 지울 뿐이라 문제없다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
@Slf4j
@Component
@RequiredArgsConstructor
@EnableConfigurationProperties(AdminActivityProperties.class)
public class AdminActivityCleaner {

    /** 한 번에 지우는 수. 오래 잠그지 않도록 나눠서 지운다 */
    static final int BATCH = 1_000;

    private final AdminActivityLogRepository adminActivityLogRepository;
    private final AdminActivityProperties properties;
    private final Clock clock;

    @Scheduled(cron = "0 30 4 * * *", zone = "Asia/Seoul")
    public void deleteExpired() {
        LocalDateTime before = LocalDateTime.now(clock).minus(properties.retention());
        long total = 0;
        int deleted;
        do {
            deleted = adminActivityLogRepository.deleteOlderThan(before, BATCH);
            total += deleted;
        } while (deleted == BATCH);
        if (total > 0) {
            log.info("보관 기간이 지난 관리자 활동 기록 삭제 count={}, before={}", total, before);
        }
    }
}
