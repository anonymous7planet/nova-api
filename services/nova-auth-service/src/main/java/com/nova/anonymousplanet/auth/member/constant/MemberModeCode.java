package com.nova.anonymousplanet.auth.member.constant;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.nova.anonymousplanet.core.constant.BaseEnum;
import com.nova.anonymousplanet.core.util.EnumUtils;
import com.nova.anonymousplanet.persistence.converter.BaseEnumConverter;
import jakarta.persistence.Converter;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.constant
 * fileName : MemberModeCode
 * author : Jinhong Min
 * date : 2026-12-26
 * description : 회원이 따로 켜고 끄는 모드. 소개팅과 맞선 중 무엇을 쓰는지는 ServiceModeCode 다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-26      Jinhong Min      최초 생성
 * ==============================================
 */
@Getter
@RequiredArgsConstructor
public enum MemberModeCode implements BaseEnum<String> {
    FRIEND("FRIEND", "친구찾기"),
    DATING("DATING", "소개팅/맞선");

    private final String code;
    private final String desc;

    @Override
    public String getName() {
        return this.name();
    }

    @JsonCreator
    public static MemberModeCode fromCode(String code) {
        return EnumUtils.fromCode(MemberModeCode.class, code);
    }

    @Converter(autoApply = true)
    public static class MemberModeCodeConverter extends BaseEnumConverter<MemberModeCode, String> {
        public MemberModeCodeConverter() {
            super(MemberModeCode.class);
        }
    }
}
