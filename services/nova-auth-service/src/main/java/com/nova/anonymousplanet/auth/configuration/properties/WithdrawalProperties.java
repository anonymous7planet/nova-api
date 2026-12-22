package com.nova.anonymousplanet.auth.configuration.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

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
        Duration rejoinAfter
) {
    public WithdrawalProperties {
        if (rejoinAfter != null && (rejoinAfter.isNegative() || rejoinAfter.isZero())) {
            throw new IllegalArgumentException("nova.auth.withdrawal.rejoin-after 는 0보다 커야 합니다 (막으려면 비워 두세요): " + rejoinAfter);
        }
    }
}
