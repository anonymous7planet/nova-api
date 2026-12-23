package com.nova.anonymousplanet.auth.configuration.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.configuration.properties
 * fileName : EmailVerificationProperties
 * author : Jinhong Min
 * date : 2026-12-23
 * description : 이메일 인증번호 설정 (nova.auth.email-verification.*). 기본: 5분 유효, 5번까지 입력, 60초마다 한 번·하루 5번까지 요청
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-23      Jinhong Min      최초 생성
 * ==============================================
 */
@ConfigurationProperties(prefix = "nova.auth.email-verification")
public record EmailVerificationProperties(
        /* 인증번호 유효 시간 */
        @DefaultValue("5m") Duration expiration,
        /* 번호 하나에 입력해 볼 수 있는 횟수. 넘으면 번호를 버린다 */
        @DefaultValue("5") int maxAttempts,
        /* 다시 요청할 수 있을 때까지 기다리는 시간 */
        @DefaultValue("60s") Duration resendInterval,
        /* 이메일 하나가 24시간 동안 요청할 수 있는 횟수 (메일 발송 비용과 메일 폭탄 방지) */
        @DefaultValue("5") int dailyLimit,
        /* 인증을 마친 뒤 받는 확인증의 유효 시간. 가입 화면을 다 채울 만큼 길게 둔다 */
        @DefaultValue("1h") Duration ticketExpiration
) {
    public EmailVerificationProperties {
        if (maxAttempts < 1 || dailyLimit < 1) {
            throw new IllegalArgumentException("nova.auth.email-verification 의 횟수 값은 1 이상이어야 합니다.");
        }
        if (expiration.isNegative() || expiration.isZero() || resendInterval.isNegative() || resendInterval.isZero()
                || ticketExpiration.isNegative() || ticketExpiration.isZero()) {
            throw new IllegalArgumentException("nova.auth.email-verification 의 시간 값은 0보다 커야 합니다.");
        }
    }
}
