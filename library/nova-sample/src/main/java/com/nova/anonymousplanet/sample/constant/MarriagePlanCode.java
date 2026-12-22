package com.nova.anonymousplanet.sample.constant;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.nova.anonymousplanet.core.constant.BaseEnum;
import com.nova.anonymousplanet.core.util.EnumUtils;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.sample.constant
 * fileName : MarriagePlanCode
 * author : Jinhong Min
 * date : 2026-12-22
 * description : 희망 결혼 시기 코드 (예시 도메인, 맞선 프로필). DB에는 code 값(20자 이내)으로 저장한다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-22      Jinhong Min      최초 생성
 * ==============================================
 */
@Getter
@RequiredArgsConstructor
public enum MarriagePlanCode implements BaseEnum<String> {

    WITHIN_1Y("WITHIN_1Y", "1년 이내"),
    WITHIN_2Y("WITHIN_2Y", "1~2년"),
    WITHIN_3Y("WITHIN_3Y", "2~3년"),
    UNDECIDED("UNDECIDED", "미정")
    ;

    private final String code;
    private final String desc;

    @Override
    public String getName() {
        return this.name();
    }

    @JsonCreator
    public static MarriagePlanCode fromCode(String code) {
        return EnumUtils.fromCode(MarriagePlanCode.class, code);
    }
}
