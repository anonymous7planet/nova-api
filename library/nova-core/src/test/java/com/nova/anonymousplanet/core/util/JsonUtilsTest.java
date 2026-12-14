package com.nova.anonymousplanet.core.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.time.LocalDateTime;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.core.util
 * fileName : JsonUtilsTest
 * author : Jinhong Min
 * date : 2026-12-12
 * description :
 * 스프링 ObjectMapper 가 준비되기 전에 쓰는 예비 매퍼가 날짜 타입을 ISO 문자열로 직렬화하는지 검증
 * (예전에는 LocalDateTime 이 있으면 예외가 나서 게이트웨이 오류 응답을 만들지 못했다)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-12      Jinhong Min      최초 생성
 * ==============================================
 */
class JsonUtilsTest {

    @Test
    @DisplayName("예비 매퍼: 스프링 매퍼와 같은 Nova 날짜 형식(yyyy-MM-dd HH:mm:ss)으로 직렬화한다")
    void fallbackMapperSupportsJavaTime() throws Exception {
        // 같은 JVM 의 다른 테스트가 스프링 매퍼를 넣어 두었을 수 있으므로 잠시 비운다
        Field field = JsonUtils.class.getDeclaredField("staticMapper");
        field.setAccessible(true);
        Object saved = field.get(null);
        field.set(null, null);
        try {
            String json = JsonUtils.getMapper().writeValueAsString(Map.of("at", LocalDateTime.of(2026, 12, 12, 9, 30)));

            assertThat(json).isEqualTo("{\"at\":\"2026-12-12 09:30:00\"}");
        } finally {
            field.set(null, saved);
        }
    }
}
