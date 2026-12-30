package com.nova.anonymousplanet.sample.constant;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.nova.anonymousplanet.core.constant.BaseEnum;
import com.nova.anonymousplanet.core.util.EnumUtils;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** 특기 (F-08). 선택지는 임시로 정한 것이라 바뀔 수 있다 */
@Getter
@RequiredArgsConstructor
public enum SpecialtyCode implements BaseEnum<String> {

    COOKING("COOKING", "요리"),
    LANGUAGE("LANGUAGE", "외국어"),
    INSTRUMENT("INSTRUMENT", "악기"),
    SPORTS("SPORTS", "운동"),
    PHOTO("PHOTO", "사진"),
    DRAWING("DRAWING", "그림"),
    SINGING("SINGING", "노래"),
    DANCE("DANCE", "춤"),
    WRITING("WRITING", "글쓰기"),
    IT("IT", "IT")
    ;

    private final String code;
    private final String desc;

    @Override
    public String getName() {
        return this.name();
    }

    @JsonCreator
    public static SpecialtyCode fromCode(String code) {
        return EnumUtils.fromCode(SpecialtyCode.class, code);
    }
}
