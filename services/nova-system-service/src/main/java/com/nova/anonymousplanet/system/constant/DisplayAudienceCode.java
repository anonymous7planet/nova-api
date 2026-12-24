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
 * fileName : DisplayAudienceCode
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 팝업·배너를 볼 사람
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
@Getter
@RequiredArgsConstructor
public enum DisplayAudienceCode implements BaseEnum<String> {

    ALL("ALL", "전체"),
    GUEST("GUEST", "로그인 전"),
    MEMBER("MEMBER", "로그인 후")
    ;

    private final String code;
    private final String desc;

    @Override
    public String getName() {
        return this.name();
    }

    @JsonCreator
    public static DisplayAudienceCode fromCode(String code) {
        return EnumUtils.fromCode(DisplayAudienceCode.class, code);
    }

    @Converter(autoApply = true)
    public static class DisplayAudienceCodeConverter extends BaseEnumConverter<DisplayAudienceCode, String> {
        public DisplayAudienceCodeConverter() {
            super(DisplayAudienceCode.class);
        }
    }
}
