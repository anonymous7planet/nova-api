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
 * fileName : DisplaySiteCode
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 팝업·배너를 노출할 사이트. 사이트가 늘면(예: 광고 사이트) 여기에 값을 추가한다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
@Getter
@RequiredArgsConstructor
public enum DisplaySiteCode implements BaseEnum<String> {

    NOVA_APP("NOVA_APP", "Nova앱"),
    NOVA_WEB("NOVA_WEB", "Nova 광고 사이트")
    ;

    private final String code;
    private final String desc;

    @Override
    public String getName() {
        return this.name();
    }

    @JsonCreator
    public static DisplaySiteCode fromCode(String code) {
        return EnumUtils.fromCode(DisplaySiteCode.class, code);
    }

    @Converter(autoApply = true)
    public static class DisplaySiteCodeConverter extends BaseEnumConverter<DisplaySiteCode, String> {
        public DisplaySiteCodeConverter() {
            super(DisplaySiteCode.class);
        }
    }
}
