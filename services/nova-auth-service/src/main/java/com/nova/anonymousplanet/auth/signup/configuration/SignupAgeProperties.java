package com.nova.anonymousplanet.auth.signup.configuration;

import com.nova.anonymousplanet.sample.constant.AgeLimits;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.signup.configuration
 * fileName : SignupAgeProperties
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 가입할 수 있는 만 나이
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
@ConfigurationProperties(prefix = "nova.auth.signup-age")
public record SignupAgeProperties(
        /* 이 나이부터 가입할 수 있다 */
        @DefaultValue("19") int min,
        /* 이 나이까지 가입할 수 있다 (임시로 49. 50세부터 막는다) */
        @DefaultValue("49") int max
) {
    public SignupAgeProperties {
        if (min < AgeLimits.ADULT_AGE) {
            throw new IllegalArgumentException("nova.auth.signup-age.min 은 " + AgeLimits.ADULT_AGE + " 이상이어야 합니다: " + min);
        }
        if (max < min) {
            throw new IllegalArgumentException("nova.auth.signup-age.max 는 min 이상이어야 합니다: " + max);
        }
    }
}
