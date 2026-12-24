package com.nova.anonymousplanet.auth.configuration.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.configuration.properties
 * fileName : AdminActivityProperties
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 관리자 활동 기록 설정
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
@ConfigurationProperties(prefix = "nova.auth.admin-activity")
public record AdminActivityProperties(
        /* 이 기간이 지난 기록은 매일 새벽에 지운다. 잘못 적어 최근 기록까지 지우지 않도록 30일보다 짧으면 시작하지 않는다 */
        @DefaultValue("365d") Duration retention
) {
    private static final Duration MIN = Duration.ofDays(30);

    public AdminActivityProperties {
        if (retention.compareTo(MIN) < 0) {
            throw new IllegalArgumentException("nova.auth.admin-activity.retention 은 30d 이상이어야 합니다: " + retention);
        }
    }
}
