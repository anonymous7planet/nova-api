package com.nova.anonymousplanet.sample.constant;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.nova.anonymousplanet.core.constant.BaseEnum;
import com.nova.anonymousplanet.core.util.EnumUtils;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.sample.constant
 * fileName : BodyTypeCode
 * author : Jinhong Min
 * date : 2026-12-22
 * description : 체형 코드 (예시 도메인, 맞선 프로필). DB에는 code 값(20자 이내)으로 저장한다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-22      Jinhong Min      최초 생성
 * ==============================================
 */
@Getter
@RequiredArgsConstructor
public enum BodyTypeCode implements BaseEnum<String> {

    SLIM("SLIM", "마른"),
    SLENDER("SLENDER", "슬림"),
    NORMAL("NORMAL", "보통"),
    CHUBBY("CHUBBY", "통통"),
    MUSCULAR("MUSCULAR", "근육")
    ;

    private final String code;
    private final String desc;

    @Override
    public String getName() {
        return this.name();
    }

    @JsonCreator
    public static BodyTypeCode fromCode(String code) {
        return EnumUtils.fromCode(BodyTypeCode.class, code);
    }
}
