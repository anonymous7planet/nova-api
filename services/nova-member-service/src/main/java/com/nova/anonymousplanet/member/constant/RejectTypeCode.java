package com.nova.anonymousplanet.member.constant;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.nova.anonymousplanet.core.constant.BaseEnum;
import com.nova.anonymousplanet.core.util.EnumUtils;
import com.nova.anonymousplanet.persistence.converter.BaseEnumConverter;
import jakarta.persistence.Converter;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** 반려 종류 */
@Getter
@RequiredArgsConstructor
public enum RejectTypeCode implements BaseEnum<String> {

    RETRY("RETRY", "바로 재신청"),
    DAYS30("DAYS30", "30일 뒤 재신청"),
    PERMANENT("PERMANENT", "영구");

    private final String code;
    private final String desc;

    @Override
    public String getName() {
        return this.name();
    }

    @JsonCreator
    public static RejectTypeCode fromCode(String code) {
        return EnumUtils.fromCode(RejectTypeCode.class, code);
    }

    @Converter(autoApply = true)
    public static class DbConverter extends BaseEnumConverter<RejectTypeCode, String> {
        public DbConverter() {
            super(RejectTypeCode.class);
        }
    }
}
