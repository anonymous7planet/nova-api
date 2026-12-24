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
 * fileName : DisplayShapeCode
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 팝업·배너의 모양. 실제로 그리는 것은 프론트가 한다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
@Getter
@RequiredArgsConstructor
public enum DisplayShapeCode implements BaseEnum<String> {

    CENTER_POPUP("CENTER_POPUP", "가운데 팝업"),
    BOTTOM_POPUP("BOTTOM_POPUP", "아래 팝업"),
    TOP_BANNER("TOP_BANNER", "띠 배너")
    ;

    private final String code;
    private final String desc;

    @Override
    public String getName() {
        return this.name();
    }

    @JsonCreator
    public static DisplayShapeCode fromCode(String code) {
        return EnumUtils.fromCode(DisplayShapeCode.class, code);
    }

    @Converter(autoApply = true)
    public static class DisplayShapeCodeConverter extends BaseEnumConverter<DisplayShapeCode, String> {
        public DisplayShapeCodeConverter() {
            super(DisplayShapeCode.class);
        }
    }
}
