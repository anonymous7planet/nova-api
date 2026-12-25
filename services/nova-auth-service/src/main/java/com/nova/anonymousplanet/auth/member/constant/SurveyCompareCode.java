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
 * fileName : SurveyCompareCode
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 설문 답변을 비교하는 방법
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
@Getter
@RequiredArgsConstructor
public enum SurveyCompareCode implements BaseEnum<String> {

    SAME("SAME", "같은 보기를 골라야 맞음"),
    CLOSE("CLOSE", "가까운 보기일수록 맞음")
    ;

    private final String code;
    private final String desc;

    @Override
    public String getName() {
        return this.name();
    }

    @JsonCreator
    public static SurveyCompareCode fromCode(String code) {
        return EnumUtils.fromCode(SurveyCompareCode.class, code);
    }

    @Converter(autoApply = true)
    public static class SurveyCompareCodeConverter extends BaseEnumConverter<SurveyCompareCode, String> {
        public SurveyCompareCodeConverter() {
            super(SurveyCompareCode.class);
        }
    }
}
