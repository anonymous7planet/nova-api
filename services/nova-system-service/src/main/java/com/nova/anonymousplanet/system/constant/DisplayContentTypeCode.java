package com.nova.anonymousplanet.system.constant;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.nova.anonymousplanet.core.constant.BaseEnum;
import com.nova.anonymousplanet.core.util.EnumUtils;
import com.nova.anonymousplanet.persistence.converter.BaseEnumConverter;
import jakarta.persistence.Converter;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.system.constant
 * fileName : DisplayContentTypeCode
 * author : Jinhong Min
 * date : 2027-01-01
 * description : 팝업·배너 종류. 만든 뒤에는 바꿀 수 없다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2027-01-01      Jinhong Min      최초 생성
 * ==============================================
 */
@Getter
@RequiredArgsConstructor
public enum DisplayContentTypeCode implements BaseEnum<String> {

    TEXT("TEXT", "글"),
    IMAGE("IMAGE", "이미지");

    private final String code;
    private final String desc;

    @Override
    public String getName() {
        return this.name();
    }

    @JsonCreator
    public static DisplayContentTypeCode fromCode(String code) {
        return EnumUtils.fromCode(DisplayContentTypeCode.class, code);
    }

    @Converter(autoApply = true)
    public static class DisplayContentTypeCodeConverter extends BaseEnumConverter<DisplayContentTypeCode, String> {
        public DisplayContentTypeCodeConverter() {
            super(DisplayContentTypeCode.class);
        }
    }
}
