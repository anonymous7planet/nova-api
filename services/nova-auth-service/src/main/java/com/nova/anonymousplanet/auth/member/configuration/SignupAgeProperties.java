package com.nova.anonymousplanet.auth.member.configuration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.configuration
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
    /** 성인과 미성년자가 서로 소개되지 않게 나누는 기능이 없으므로, 설정만으로는 이보다 낮출 수 없다 */
    public static final int ADULT_AGE = 19;

    public SignupAgeProperties {
        if (min < ADULT_AGE) {
            throw new IllegalArgumentException("nova.auth.signup-age.min 은 " + ADULT_AGE + " 이상이어야 합니다: " + min);
        }
        if (max < min) {
            throw new IllegalArgumentException("nova.auth.signup-age.max 는 min 이상이어야 합니다: " + max);
        }
    }
}
