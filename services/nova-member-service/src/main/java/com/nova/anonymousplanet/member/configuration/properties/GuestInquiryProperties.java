package com.nova.anonymousplanet.member.configuration.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.LocalDate;
import java.time.Period;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.configuration.properties
 * fileName : GuestInquiryProperties
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 비회원 문의의 보관 기간
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
@ConfigurationProperties(prefix = "nova.auth.guest-inquiry")
public record GuestInquiryProperties(
        /*
         * 답변하고 이 기간이 지나면 문의를 지운다 (예: 1y = 1년). 되돌릴 수 없으므로 비우면(기본) 지우지 않는다.
         * 잘못 적어 방금 답변한 문의까지 지우지 않도록 30일보다 짧으면 시작하지 않는다
         */
        Period purgeAfter
) {
    private static final LocalDate ANY_DAY = LocalDate.of(2026, 1, 1);
    private static final int MIN_PURGE_DAYS = 30;

    public GuestInquiryProperties {
        if (purgeAfter != null && ANY_DAY.plus(purgeAfter).isBefore(ANY_DAY.plusDays(MIN_PURGE_DAYS))) {
            throw new IllegalArgumentException("nova.auth.guest-inquiry.purge-after 는 30d 이상이어야 합니다 (지우지 않으려면 비워 두세요): " + purgeAfter);
        }
    }
}
