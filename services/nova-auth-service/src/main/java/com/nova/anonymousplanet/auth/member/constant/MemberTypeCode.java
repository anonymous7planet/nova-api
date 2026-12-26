package com.nova.anonymousplanet.auth.member.constant;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.nova.anonymousplanet.core.constant.BaseEnum;
import com.nova.anonymousplanet.core.util.EnumUtils;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.constant
 * fileName : MemberTypeCode
 * author : Jinhong Min
 * date : 2026-12-26
 * description : 관리자 회원 구분. 겹치지 않고, 가입 승인을 기다리는 회원은 어디에도 넣지 않는다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-26      Jinhong Min      최초 생성
 * ==============================================
 */
@Getter
@RequiredArgsConstructor
public enum MemberTypeCode implements BaseEnum<String> {

    GENERAL("GENERAL", "일반회원 (소개팅/맞선을 켜지 않은 회원)"),
    DATE("DATE", "소개팅 회원"),
    MATCH("MATCH", "맞선 회원")
    ;

    private final String code;
    private final String desc;

    @Override
    public String getName() {
        return this.name();
    }

    @JsonCreator
    public static MemberTypeCode fromCode(String code) {
        return EnumUtils.fromCode(MemberTypeCode.class, code);
    }
}
