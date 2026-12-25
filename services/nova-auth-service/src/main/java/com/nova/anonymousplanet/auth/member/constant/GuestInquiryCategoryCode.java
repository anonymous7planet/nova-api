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
 * fileName : GuestInquiryCategoryCode
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 비회원 문의의 분류
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
@Getter
@RequiredArgsConstructor
public enum GuestInquiryCategoryCode implements BaseEnum<String> {

    SERVICE("SERVICE", "서비스 이용"),
    SIGNUP("SIGNUP", "가입"),
    PARTNERSHIP("PARTNERSHIP", "제휴·광고"),
    OTHER("OTHER", "기타")
    ;

    private final String code;
    private final String desc;

    @Override
    public String getName() {
        return this.name();
    }

    @JsonCreator
    public static GuestInquiryCategoryCode fromCode(String code) {
        return EnumUtils.fromCode(GuestInquiryCategoryCode.class, code);
    }

    @Converter(autoApply = true)
    public static class GuestInquiryCategoryCodeConverter extends BaseEnumConverter<GuestInquiryCategoryCode, String> {
        public GuestInquiryCategoryCodeConverter() {
            super(GuestInquiryCategoryCode.class);
        }
    }
}
