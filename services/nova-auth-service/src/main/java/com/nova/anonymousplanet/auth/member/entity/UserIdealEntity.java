package com.nova.anonymousplanet.auth.member.entity;

import com.nova.anonymousplanet.auth.member.dto.v1.PreferenceDto;
import com.nova.anonymousplanet.persistence.common.BaseEntity;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Converter;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import tools.jackson.databind.json.JsonMapper;

import java.io.Serializable;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.entity
 * fileName : UserIdealEntity
 * author : Jinhong Min
 * date : 2026-01-05
 * description : 이상형. 정하지 않은 회원은 행이 없다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-01-05      Jinhong Min      최초 생성
 * 2026-12-25      Jinhong Min      조건 추가
 * ==============================================
 */
@Entity
@Table(name = "tb_user_ideal")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UserIdealEntity extends BaseEntity implements Serializable {

    @Id
    @Column(name = "user_id", comment = "회원 ID")
    private Long userId;

    @Convert(converter = PreferenceConverter.class)
    @Column(name = "preference", nullable = false, length = 4000, comment = "이상형 조건 (JSON)")
    private PreferenceDto.Preference preference;

    public static UserIdealEntity create(Long userId, PreferenceDto.Preference preference) {
        UserIdealEntity entity = new UserIdealEntity();
        entity.userId = userId;
        entity.preference = preference;
        return entity;
    }

    public void change(PreferenceDto.Preference preference) {
        this.preference = preference;
    }

    /** 조건은 소개할 때 통째로 읽기만 하므로 항목마다 칸을 두지 않고 JSON 으로 저장한다 */
    @Converter
    static class PreferenceConverter implements AttributeConverter<PreferenceDto.Preference, String> {

        private static final JsonMapper JSON = JsonMapper.builder().build();

        @Override
        public String convertToDatabaseColumn(PreferenceDto.Preference preference) {
            return preference == null ? null : JSON.writeValueAsString(preference);
        }

        @Override
        public PreferenceDto.Preference convertToEntityAttribute(String json) {
            return json == null ? null : JSON.readValue(json, PreferenceDto.Preference.class);
        }
    }
}
