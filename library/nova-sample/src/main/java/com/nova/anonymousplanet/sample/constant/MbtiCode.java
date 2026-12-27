package com.nova.anonymousplanet.sample.constant;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.nova.anonymousplanet.core.constant.BaseEnum;
import com.nova.anonymousplanet.core.util.EnumUtils;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.sample.constant
 * fileName : MbtiCode
 * author : Jinhong Min
 * date : 2025-04-30
 * description :
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2025-04-30      Jinhong Min      최초 생성
 * 2026-12-27      Jinhong Min      NONE 의 이름을 "모름"으로 변경
 * ==============================================
 */
@Getter
@RequiredArgsConstructor
public enum MbtiCode implements BaseEnum<String> {

    ISTJ("ISTJ", "ISTJ"),
    ISFJ("ISFJ", "ISFJ"),
    INFJ("INFJ", "INFJ"),
    INTJ("INTJ", "INTJ"),
    ISTP("ISTP", "ISTP"),
    ISFP("ISFP", "ISFP"),
    INFP("INFP", "INFP"),
    INTP("INTP", "INTP"),
    ESTP("ESTP", "ESTP"),
    ESFP("ESFP", "ESFP"),
    ENFP("ENFP", "ENFP"),
    ENTP("ENTP", "ENTP"),
    ESTJ("ESTJ", "ESTJ"),
    ESFJ("ESFJ", "ESFJ"),
    ENFJ("ENFJ", "ENFJ"),
    ENTJ("ENTJ", "ENTJ"),
    NONE("NONE", "모름") // 프로필에 보여 주지 않는다
    ;

    private final String code;
    private final String desc;

    @Override
    public String getName() {
        return this.name();
    }

    @JsonCreator
    public static MbtiCode fromCode(String code) {
        return EnumUtils.fromCode(MbtiCode.class, code);
    }
}
