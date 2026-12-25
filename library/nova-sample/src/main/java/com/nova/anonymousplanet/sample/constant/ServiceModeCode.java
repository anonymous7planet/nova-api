package com.nova.anonymousplanet.sample.constant;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.nova.anonymousplanet.core.constant.BaseEnum;
import com.nova.anonymousplanet.core.util.EnumUtils;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.sample.constant
 * fileName : ServiceModeCode
 * author : Jinhong Min
 * date : 2026-01-06
 * description :
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-01-06      Jinhong Min      최초 생성
 * ==============================================
 */
@Getter
@RequiredArgsConstructor
public enum ServiceModeCode implements BaseEnum<String> {

    NONE("NONE", "미승인"),
    FRIEND("FRIEND", "소개팅"),
    MATCH_PENDING("MATCH_PENDING", "맞선 승인 대기"),
    MATCH("MATCH", "맞선")
    ;

    private final String code;
    private final String desc;

    @Override
    public String getName() {
        return this.name();
    }

    @JsonCreator
    public static ServiceModeCode fromCode(String code) {
        return EnumUtils.fromCode(ServiceModeCode.class, code);
    }
}
