package com.nova.anonymousplanet.auth.member.constant;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.nova.anonymousplanet.core.constant.BaseEnum;
import com.nova.anonymousplanet.core.util.EnumUtils;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.constant
 * fileName : DatingItemCode
 * author : Jinhong Min
 * date : 2026-12-26
 * description : 소개팅/맞선을 쓰려면 채워야 하는 항목. matchOnly 는 맞선에서만 필요하다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-26      Jinhong Min      최초 생성
 * ==============================================
 */
@Getter
@RequiredArgsConstructor
public enum DatingItemCode implements BaseEnum<String> {
    PHOTO("PHOTO", "사진 3장", false),
    ID_PHOTO("ID_PHOTO", "증명사진", false),
    HOBBY("HOBBY", "관심사", false),
    INTRODUCTION("INTRODUCTION", "자기소개", false),
    HEIGHT("HEIGHT", "키", false),
    JOB("JOB", "직업", false),
    EDUCATION("EDUCATION", "최종 학력", false),
    RELIGION("RELIGION", "종교", false),
    SMOKING("SMOKING", "흡연", false),
    DRINKING("DRINKING", "음주", false),
    PREFERENCE("PREFERENCE", "이상형", false),
    INCOME("INCOME", "소득", true),
    BODY_TYPE("BODY_TYPE", "체형", true),
    MARITAL_STATUS("MARITAL_STATUS", "결혼 여부", true),
    CHILDREN("CHILDREN", "자녀", true),
    MARRIAGE_PLAN("MARRIAGE_PLAN", "결혼 계획", true),
    SIBLING("SIBLING", "형제 관계", true),
    MBTI("MBTI", "MBTI", true),
    BLOOD_TYPE("BLOOD_TYPE", "혈액형", true);

    private final String code;
    private final String desc;
    private final boolean matchOnly;

    @Override
    public String getName() {
        return this.name();
    }

    @JsonCreator
    public static DatingItemCode fromCode(String code) {
        return EnumUtils.fromCode(DatingItemCode.class, code);
    }
}
