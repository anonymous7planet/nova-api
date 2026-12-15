package com.nova.anonymousplanet.core.util;

import com.nova.anonymousplanet.core.configuration.NovaJacksonAutoConfiguration;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.util.Optional;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.core.util
 * fileName : JsonUtils
 * author : Jinhong Min
 * date : 2026-03-15
 * description :
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-03-15      Jinhong Min      최초 생성
 * 2026-12-10      Jinhong Min      @Component 제거, NovaJacksonAutoConfiguration에서 빈으로 등록
 * 2026-12-12      Jinhong Min      예비 매퍼가 날짜 타입(LocalDateTime)을 직렬화하지 못하던 문제 수정
 * 2026-12-15      Jinhong Min      fromJson 에 null·빈 문자열을 넣으면 예외 대신 Optional.empty() 반환
 * ==============================================
 */
@Slf4j
@RequiredArgsConstructor
public class JsonUtils {

    private final ObjectMapper objectMapper;
    private static ObjectMapper staticMapper;

    /** 스프링 JsonMapper 가 아직 없을 때 쓰는 예비 매퍼 (스프링 매퍼와 같은 Nova 규칙) */
    private static final ObjectMapper FALLBACK =
            NovaJacksonAutoConfiguration.applyNovaDefaults(JsonMapper.builder()).build();

    @PostConstruct
    private void init() {
        staticMapper = objectMapper;
    }

    /**
     * 객체를 JSON 문자열로 변환
     */
    public static String toJson(Object obj) {
        try {
            return getMapper().writeValueAsString(obj);
        } catch (JacksonException e) {
            log.error("JSON Serialization Error: {}", e.getMessage());
            return null;
        }
    }

    /**
     * JSON 문자열을 객체로 변환. null·빈 문자열이거나 변환할 수 없으면 Optional.empty()
     */
    public static <T> Optional<T> fromJson(String json, Class<T> clazz) {
        if (json == null || json.isBlank()) {
            return Optional.empty();
        }
        try {
            return Optional.ofNullable(getMapper().readValue(json, clazz));
        } catch (JacksonException e) {
            log.error("JSON Deserialization Error: {}", e.getMessage());
            return Optional.empty();
        }
    }

    public static ObjectMapper getMapper() {
        if (staticMapper == null) {
            log.warn("ObjectMapper is not yet initialized. Returning a fallback instance.");
            return FALLBACK; // 스프링 빈이 준비되기 전(또는 단위 테스트)에도 날짜 타입을 직렬화할 수 있도록
        }
        return staticMapper;
    }
}
