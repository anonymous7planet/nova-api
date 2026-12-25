package com.nova.anonymousplanet.auth.member.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.service
 * fileName : WithdrawnMemberCleaner
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 기간이 지난 탈퇴 회원의 개인정보를 매일 새벽에 지운다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class WithdrawnMemberCleaner {

    static final int BATCH = 100;

    private final WithdrawnMemberPurgeService purgeService;

    /** 한 명씩 따로 처리한다. 실패한 회원은 건너뛰고 다음 날 다시 한다 */
    @Scheduled(cron = "0 50 4 * * *", zone = "Asia/Seoul")
    public void purgeExpired() {
        long done = 0;
        long failed = 0;
        List<Long> targets = purgeService.findTargets(0L, BATCH);
        while (!targets.isEmpty()) {
            for (Long userId : targets) {
                try {
                    purgeService.purge(userId);
                    done++;
                } catch (RuntimeException e) {
                    failed++;
                    log.error("탈퇴 회원 개인정보 삭제 실패. 다음 날 다시 한다 userId={}", userId, e);
                }
            }
            targets = purgeService.findTargets(targets.getLast(), BATCH);
        }
        if (done + failed > 0) {
            log.info("탈퇴 회원 개인정보 삭제 완료 done={}, failed={}", done, failed);
        }
    }
}
