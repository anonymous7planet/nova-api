package com.nova.anonymousplanet.auth.member.constant;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.nova.anonymousplanet.core.constant.BaseEnum;
import com.nova.anonymousplanet.core.util.EnumUtils;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.constant
 * fileName : InquiryStatusCode
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 고객센터 문의 상태. 저장하지 않고 답변 일시로 정한다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
@Getter
@RequiredArgsConstructor
public enum InquiryStatusCode implements BaseEnum<String> {

    RECEIVED("RECEIVED", "접수"),
    ANSWERED("ANSWERED", "답변 완료")
    ;

    private final String code;
    private final String desc;

    @Override
    public String getName() {
        return this.name();
    }

    @JsonCreator
    public static InquiryStatusCode fromCode(String code) {
        return EnumUtils.fromCode(InquiryStatusCode.class, code);
    }
}
