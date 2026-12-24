package com.nova.anonymousplanet.auth.activity;

import com.nova.anonymousplanet.core.model.activity.ActivityChange;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.activity
 * fileName : ActivityChangesConverter
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 바꾸기 전/후 값 목록을 JSON 글자로 저장한다. 바뀐 것이 없으면 NULL
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
@Converter
public class ActivityChangesConverter implements AttributeConverter<List<ActivityChange>, String> {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final TypeReference<List<ActivityChange>> TYPE = new TypeReference<>() { };

    @Override
    public String convertToDatabaseColumn(List<ActivityChange> changes) {
        return changes == null || changes.isEmpty() ? null : JSON.writeValueAsString(changes);
    }

    @Override
    public List<ActivityChange> convertToEntityAttribute(String value) {
        return value == null ? List.of() : JSON.readValue(value, TYPE);
    }
}
