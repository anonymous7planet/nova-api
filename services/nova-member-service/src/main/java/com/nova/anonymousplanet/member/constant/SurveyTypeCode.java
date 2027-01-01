package com.nova.anonymousplanet.member.constant;


import com.fasterxml.jackson.annotation.JsonCreator;
import com.nova.anonymousplanet.core.constant.BaseEnum;
import com.nova.anonymousplanet.core.util.EnumUtils;
import com.nova.anonymousplanet.persistence.converter.BaseEnumConverter;
import jakarta.persistence.Converter;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.constant
 * fileName : SurveyTypeCode
 * author : Jinhong Min
 * date : 2027-01-01
 * description : 설문 문항 유형
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2027-01-01      Jinhong Min      최초 생성
 * ==============================================
 */
@Getter
@RequiredArgsConstructor
public enum SurveyTypeCode implements BaseEnum<String> {

    CHOICE("CHOICE", "객관식"),
    TEXT("TEXT", "주관식")
    ;

    private final String code;
    private final String desc;

    @Override
    public String getName() {
        return this.name();
    }

    @JsonCreator
    public static SurveyTypeCode fromCode(String code) {
        return EnumUtils.fromCode(SurveyTypeCode.class, code);
    }

    @Converter(autoApply = true)
    public static class SurveyTypeCodeConverter extends BaseEnumConverter<SurveyTypeCode, String> {
        public SurveyTypeCodeConverter() {
            super(SurveyTypeCode.class);
        }
    }
}
