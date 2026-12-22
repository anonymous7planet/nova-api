package com.nova.anonymousplanet.sample.constant;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.nova.anonymousplanet.core.constant.BaseEnum;
import com.nova.anonymousplanet.core.util.EnumUtils;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.sample.constant
 * fileName : SiblingOrderCode
 * author : Jinhong Min
 * date : 2026-12-22
 * description : 형제 관계 코드 (예시 도메인, 맞선 프로필). DB에는 code 값(20자 이내)으로 저장한다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-22      Jinhong Min      최초 생성
 * ==============================================
 */
@Getter
@RequiredArgsConstructor
public enum SiblingOrderCode implements BaseEnum<String> {

    ONLY("ONLY", "외동"),
    FIRST("FIRST", "첫째"),
    SECOND("SECOND", "둘째"),
    THIRD_OR_LATER("THIRD_OR_LATER", "셋째 이상"),
    YOUNGEST("YOUNGEST", "막내")
    ;

    private final String code;
    private final String desc;

    @Override
    public String getName() {
        return this.name();
    }

    @JsonCreator
    public static SiblingOrderCode fromCode(String code) {
        return EnumUtils.fromCode(SiblingOrderCode.class, code);
    }
}
