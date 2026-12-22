package com.nova.anonymousplanet.sample.constant;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.nova.anonymousplanet.core.constant.BaseEnum;
import com.nova.anonymousplanet.core.util.EnumUtils;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.sample.constant
 * fileName : IncomeRangeCode
 * author : Jinhong Min
 * date : 2026-12-22
 * description : 연소득 구간 코드 (예시 도메인, 맞선 프로필). DB에는 code 값(20자 이내)으로 저장한다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-22      Jinhong Min      최초 생성
 * ==============================================
 */
@Getter
@RequiredArgsConstructor
public enum IncomeRangeCode implements BaseEnum<String> {

    UNDER_30M("UNDER_30M", "3천만원 미만"),
    FROM_30M_TO_50M("FROM_30M_TO_50M", "3천만~5천만원"),
    FROM_50M_TO_70M("FROM_50M_TO_70M", "5천만~7천만원"),
    FROM_70M_TO_100M("FROM_70M_TO_100M", "7천만~1억원"),
    OVER_100M("OVER_100M", "1억원 이상"),
    PRIVATE("PRIVATE", "비공개")
    ;

    private final String code;
    private final String desc;

    @Override
    public String getName() {
        return this.name();
    }

    @JsonCreator
    public static IncomeRangeCode fromCode(String code) {
        return EnumUtils.fromCode(IncomeRangeCode.class, code);
    }
}
