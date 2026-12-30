package com.nova.anonymousplanet.member.constant;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.nova.anonymousplanet.core.constant.BaseEnum;
import com.nova.anonymousplanet.core.util.EnumUtils;
import com.nova.anonymousplanet.persistence.converter.BaseEnumConverter;
import jakarta.persistence.Converter;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** 승인 신청의 단계 */
@Getter
@RequiredArgsConstructor
public enum ApplicationStageCode implements BaseEnum<String> {

    SIGNUP("SIGNUP", "회원가입"),
    DATING("DATING", "소개팅"),
    MATCH("MATCH", "맞선");

    private final String code;
    private final String desc;

    @Override
    public String getName() {
        return this.name();
    }

    @JsonCreator
    public static ApplicationStageCode fromCode(String code) {
        return EnumUtils.fromCode(ApplicationStageCode.class, code);
    }

    @Converter(autoApply = true)
    public static class DbConverter extends BaseEnumConverter<ApplicationStageCode, String> {
        public DbConverter() {
            super(ApplicationStageCode.class);
        }
    }
}
