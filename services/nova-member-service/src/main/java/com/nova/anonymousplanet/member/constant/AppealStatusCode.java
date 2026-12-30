package com.nova.anonymousplanet.member.constant;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.nova.anonymousplanet.core.constant.BaseEnum;
import com.nova.anonymousplanet.core.util.EnumUtils;
import com.nova.anonymousplanet.persistence.converter.BaseEnumConverter;
import jakarta.persistence.Converter;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** 영구 반려 이의의 상태 */
@Getter
@RequiredArgsConstructor
public enum AppealStatusCode implements BaseEnum<String> {

    WAITING("WAITING", "확인 대기"),
    ACCEPTED("ACCEPTED", "받아들임"),
    DECLINED("DECLINED", "받아들이지 않음");

    private final String code;
    private final String desc;

    @Override
    public String getName() {
        return this.name();
    }

    @JsonCreator
    public static AppealStatusCode fromCode(String code) {
        return EnumUtils.fromCode(AppealStatusCode.class, code);
    }

    @Converter(autoApply = true)
    public static class DbConverter extends BaseEnumConverter<AppealStatusCode, String> {
        public DbConverter() {
            super(AppealStatusCode.class);
        }
    }
}
