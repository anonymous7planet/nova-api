package com.nova.anonymousplanet.persistence.converter;

import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import com.nova.anonymousplanet.core.util.JsonUtils;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

import java.util.ArrayList;
import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.persistence.converter
 * fileName : JsonListConverter
 * author : Jinhong Min
 * date : 2026-02-04
 * description : JSONArray형태의 문자열 데이터를 List<String>으로 변환
 * 현재 사용하는 곳은 없다. 나중에 필요할 때 쓰도록 남겨 둔다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-02-04      Jinhong Min      최초 생성
 * 2026-12-15      Jinhong Min      변환 실패 시 빈 목록으로 바꾸지 않고 예외 발생 (저장 시 원본이 사라지는 것 방지)
 * ==============================================
 */

@Converter
public class JsonListConverter implements AttributeConverter<List<String>, String> {

    @Override
    public String convertToDatabaseColumn(List<String> attribute) {
        if (attribute == null || attribute.isEmpty()) {
            return "[]";
        }
        try {
            return JsonUtils.getMapper().writeValueAsString(attribute);
        } catch (JacksonException e) {
            throw new IllegalArgumentException("목록을 JSON 문자열로 변환하지 못했습니다.", e);
        }
    }

    @Override
    public List<String> convertToEntityAttribute(String dbData) {
        if (dbData == null || dbData.isBlank()) {
            return new ArrayList<>();
        }
        try {
            List<String> value = JsonUtils.getMapper().readValue(dbData, new TypeReference<List<String>>() {});
            return value != null ? value : new ArrayList<>();
        } catch (JacksonException e) {
            // 빈 목록으로 바꾸면 엔티티를 저장할 때 원본이 사라진다. 원본 내용은 메시지에 넣지 않는다.
            throw new IllegalStateException("DB에 저장된 JSON(List)을 읽지 못했습니다.", e);
        }
    }
}
