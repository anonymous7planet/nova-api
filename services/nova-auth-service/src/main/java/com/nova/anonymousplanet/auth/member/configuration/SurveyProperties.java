package com.nova.anonymousplanet.auth.member.configuration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.configuration
 * fileName : SurveyProperties
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 맞선 설문에서 하루에 물을 문항 수
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
@ConfigurationProperties(prefix = "nova.auth.survey")
public record SurveyProperties(
        /* 하루 문항 수. 한 번에 많이 물으면 부담스러우므로 1~3개만 된다 */
        @DefaultValue("3") int dailyCount
) {
    public SurveyProperties {
        if (dailyCount < 1 || dailyCount > 3) {
            throw new IllegalArgumentException("nova.auth.survey.daily-count 는 1~3이어야 합니다: " + dailyCount);
        }
    }
}
