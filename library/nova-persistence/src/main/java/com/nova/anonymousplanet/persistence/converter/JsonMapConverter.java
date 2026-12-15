package com.nova.anonymousplanet.persistence.converter;

import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

import java.util.HashMap;
import java.util.Map;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.persistence.converter
 * fileName : JsonMapConverter
 * author : Jinhong Min
 * date : 2026-02-06
 * description :
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-02-06      Jinhong Min      최초 생성
 * 2026-12-15      Jinhong Min      깨진 JSON을 빈 값으로 바꾸지 않고 예외 발생 (저장 시 원본이 사라지는 것 방지)
 * ==============================================
 */
@Converter
public class JsonMapConverter extends AbstractJsonConverter<Map<String,Object>>{


    @Override
    public Map<String, Object> convertToEntityAttribute(String dbData) {
        if (dbData == null || dbData.isBlank()) return new HashMap<>();
        try {
            Map<String, Object> value = getObjectMapper().readValue(dbData, new TypeReference<Map<String, Object>>() {});
            return value != null ? value : new HashMap<>();
        } catch (JacksonException e) {
            // 빈 값으로 바꾸면 엔티티를 저장할 때 원본이 사라진다. 원본 내용은 메시지에 넣지 않는다.
            throw new IllegalStateException("DB에 저장된 JSON(Map)을 읽지 못했습니다.", e);
        }
    }
}
