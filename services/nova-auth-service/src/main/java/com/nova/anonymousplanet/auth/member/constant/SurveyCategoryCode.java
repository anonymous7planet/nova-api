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
 * fileName : SurveyCategoryCode
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 맞선 설문 문항의 분류
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
@Getter
@RequiredArgsConstructor
public enum SurveyCategoryCode implements BaseEnum<String> {

    MARRIAGE("MARRIAGE", "결혼관"),
    DATING("DATING", "연애"),
    MONEY("MONEY", "돈"),
    FAMILY("FAMILY", "가족과 자녀"),
    CONFLICT("CONFLICT", "갈등과 대화"),
    LIFESTYLE("LIFESTYLE", "생활 습관"),
    LEISURE("LEISURE", "여가와 취미"),
    WORK("WORK", "일과 목표"),
    PERSONALITY("PERSONALITY", "성격과 마음"),
    LIFE("LIFE", "살고 싶은 삶")
    ;

    private final String code;
    private final String desc;

    @Override
    public String getName() {
        return this.name();
    }

    @JsonCreator
    public static SurveyCategoryCode fromCode(String code) {
        return EnumUtils.fromCode(SurveyCategoryCode.class, code);
    }

    @Converter(autoApply = true)
    public static class SurveyCategoryCodeConverter extends BaseEnumConverter<SurveyCategoryCode, String> {
        public SurveyCategoryCodeConverter() {
            super(SurveyCategoryCode.class);
        }
    }
}
