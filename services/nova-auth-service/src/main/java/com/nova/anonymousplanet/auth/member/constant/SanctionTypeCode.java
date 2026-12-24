package com.nova.anonymousplanet.auth.member.constant;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.nova.anonymousplanet.core.constant.BaseEnum;
import com.nova.anonymousplanet.core.util.EnumUtils;
import com.nova.anonymousplanet.persistence.converter.BaseEnumConverter;
import jakarta.persistence.Converter;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.constant
 * fileName : SanctionTypeCode
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 제재 종류. PERMANENT_REVIEW 는 30일 정지한 채로 최고관리자의 결정을 기다리는 상태
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
@Getter
@RequiredArgsConstructor
public enum SanctionTypeCode implements BaseEnum<String> {

    WARNING("WARNING", "경고"),
    SUSPENSION("SUSPENSION", "기간 정지"),
    PERMANENT_REVIEW("PERMANENT_REVIEW", "영구 정지 검토"),
    PERMANENT("PERMANENT", "영구 정지")
    ;

    private final String code;
    private final String desc;

    @Override
    public String getName() {
        return this.name();
    }

    @JsonCreator
    public static SanctionTypeCode fromCode(String code) {
        return EnumUtils.fromCode(SanctionTypeCode.class, code);
    }

    @Converter(autoApply = true)
    public static class SanctionTypeCodeConverter extends BaseEnumConverter<SanctionTypeCode, String> {
        public SanctionTypeCodeConverter() {
            super(SanctionTypeCode.class);
        }
    }
}
