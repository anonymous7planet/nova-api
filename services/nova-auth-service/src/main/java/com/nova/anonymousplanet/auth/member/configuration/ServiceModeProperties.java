package com.nova.anonymousplanet.auth.member.configuration;

import com.nova.anonymousplanet.sample.constant.AgeLimits;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.configuration
 * fileName : ServiceModeProperties
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 서비스를 나누는 만 나이. 바꾸면 서버가 시작될 때 기존 회원도 옮긴다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
@ConfigurationProperties(prefix = "nova.auth.service-mode")
public record ServiceModeProperties(
        /* 이 나이부터 맞선도 고를 수 있다. 그 전에는 소개팅(DATE)만 */
        @DefaultValue("24") int matchFrom,
        /* 이 나이부터 맞선(MATCH)만 */
        @DefaultValue("31") int matchOnlyFrom
) {
    public ServiceModeProperties {
        if (matchFrom < AgeLimits.ADULT_AGE || matchOnlyFrom < matchFrom) {
            throw new IllegalArgumentException("nova.auth.service-mode 는 " + AgeLimits.ADULT_AGE
                    + " <= match-from <= match-only-from 이어야 합니다: " + matchFrom + ", " + matchOnlyFrom);
        }
    }
}
