package com.nova.anonymousplanet.system.constant;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.nova.anonymousplanet.core.constant.BaseEnum;
import com.nova.anonymousplanet.core.util.EnumUtils;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.system.constant
 * fileName : DisplayStatusCode
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 팝업·배너의 지금 상태. 저장하지 않고 켜짐 여부와 기간으로 계산한다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
@Getter
@RequiredArgsConstructor
public enum DisplayStatusCode implements BaseEnum<String> {

    HIDDEN("HIDDEN", "꺼짐"),
    SCHEDULED("SCHEDULED", "예약"),
    ACTIVE("ACTIVE", "노출 중"),
    ENDED("ENDED", "종료")
    ;

    private final String code;
    private final String desc;

    @Override
    public String getName() {
        return this.name();
    }

    @JsonCreator
    public static DisplayStatusCode fromCode(String code) {
        return EnumUtils.fromCode(DisplayStatusCode.class, code);
    }
}
