package com.nova.anonymousplanet.auth.member.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.service
 * fileName : ReportEvidenceCleaner
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 매일 새벽 보관 기간이 지난 신고 증거를 지운다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ReportEvidenceCleaner {

    static final int BATCH = 100;

    private final ReportEvidencePurgeService purgeService;

    /** 한 건씩 따로 처리한다. 실패한 신고는 건너뛰고 다음 날 다시 한다 */
    @Scheduled(cron = "0 10 5 * * *", zone = "Asia/Seoul")
    public void purgeExpired() {
        long done = 0;
        long failed = 0;
        List<Long> targets = purgeService.findTargets(0L, BATCH);
        while (!targets.isEmpty()) {
            for (Long reportId : targets) {
                try {
                    purgeService.purge(reportId);
                    done++;
                } catch (RuntimeException e) {
                    failed++;
                    log.error("신고 증거 삭제 실패. 다음 날 다시 한다 reportId={}", reportId, e);
                }
            }
            targets = purgeService.findTargets(targets.getLast(), BATCH);
        }
        if (done + failed > 0) {
            log.info("신고 증거 삭제 완료 done={}, failed={}", done, failed);
        }
    }
}
