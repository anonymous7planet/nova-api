package com.nova.anonymousplanet.member.configuration.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.LocalDate;
import java.time.Period;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.configuration.properties
 * fileName : ReportEvidenceProperties
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 신고 증거 보관 설정 (nova.auth.report-evidence.*)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
@ConfigurationProperties(prefix = "nova.auth.report-evidence")
public record ReportEvidenceProperties(
        /*
         * 신고 처리가 끝나고 이 기간이 지나면 신고 내용과 증거를 지운다 (예: 2y = 2년). 되돌릴 수 없으므로 비우면(기본) 지우지 않는다.
         * 잘못 적어 방금 처리한 신고까지 지우지 않도록 30일보다 짧으면 시작하지 않는다
         */
        Period purgeAfter
) {
    private static final LocalDate ANY_DAY = LocalDate.of(2026, 1, 1);
    private static final int MIN_PURGE_DAYS = 30;

    public ReportEvidenceProperties {
        if (purgeAfter != null && ANY_DAY.plus(purgeAfter).isBefore(ANY_DAY.plusDays(MIN_PURGE_DAYS))) {
            throw new IllegalArgumentException("nova.auth.report-evidence.purge-after 는 30d 이상이어야 합니다 (지우지 않으려면 비워 두세요): " + purgeAfter);
        }
    }
}
