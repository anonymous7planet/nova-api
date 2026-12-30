package com.nova.anonymousplanet.member.configuration.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.time.LocalDate;
import java.time.Period;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.configuration.properties
 * fileName : WithdrawalProperties
 * author : Jinhong Min
 * date : 2026-12-22
 * description : 탈퇴 설정 (nova.auth.withdrawal.*). 재가입 허용 기간: 비우면 재가입을 막는다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-22      Jinhong Min      최초 생성
 * ==============================================
 */
@ConfigurationProperties(prefix = "nova.auth.withdrawal")
public record WithdrawalProperties(
        /*
         * 탈퇴 후 이 기간이 지나면 같은 이메일·휴대폰·CI로 다시 가입할 수 있다 (예: 30d).
         * 비우면(기본) 다시 가입할 수 없다.
         */
        Duration rejoinAfter,
        /*
         * 탈퇴 후 이 기간이 지나면 개인정보를 지운다 (예: 6m = 6개월). 되돌릴 수 없으므로 비우면(기본) 지우지 않는다.
         * 잘못 적어 방금 탈퇴한 회원까지 지우지 않도록 30일보다 짧으면 시작하지 않는다
         */
        Period purgeAfter
) {
    private static final LocalDate ANY_DAY = LocalDate.of(2026, 1, 1);
    private static final int MIN_PURGE_DAYS = 30;

    public WithdrawalProperties {
        if (rejoinAfter != null && (rejoinAfter.isNegative() || rejoinAfter.isZero())) {
            throw new IllegalArgumentException("nova.auth.withdrawal.rejoin-after 는 0보다 커야 합니다 (막으려면 비워 두세요): " + rejoinAfter);
        }
        if (purgeAfter != null && ANY_DAY.plus(purgeAfter).isBefore(ANY_DAY.plusDays(MIN_PURGE_DAYS))) {
            throw new IllegalArgumentException("nova.auth.withdrawal.purge-after 는 30d 이상이어야 합니다 (지우지 않으려면 비워 두세요): " + purgeAfter);
        }
    }
}
