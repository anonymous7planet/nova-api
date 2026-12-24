package com.nova.anonymousplanet.system.constant;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.nova.anonymousplanet.core.constant.BaseEnum;
import com.nova.anonymousplanet.core.util.EnumUtils;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.system.constant
 * fileName : NoticeStatusCode
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 공지사항의 지금 상태. 저장하지 않고 공개 여부와 게시 일시로 계산한다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
@Getter
@RequiredArgsConstructor
public enum NoticeStatusCode implements BaseEnum<String> {

    HIDDEN("HIDDEN", "숨김"),
    SCHEDULED("SCHEDULED", "예약"),
    ACTIVE("ACTIVE", "게시 중")
    ;

    private final String code;
    private final String desc;

    @Override
    public String getName() {
        return this.name();
    }

    @JsonCreator
    public static NoticeStatusCode fromCode(String code) {
        return EnumUtils.fromCode(NoticeStatusCode.class, code);
    }
}
