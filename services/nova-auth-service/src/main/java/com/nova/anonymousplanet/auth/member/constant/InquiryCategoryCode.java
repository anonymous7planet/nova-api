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
 * fileName : InquiryCategoryCode
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 고객센터 문의 종류
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
@Getter
@RequiredArgsConstructor
public enum InquiryCategoryCode implements BaseEnum<String> {

    ACCOUNT("ACCOUNT", "계정"),
    MATCHING("MATCHING", "매칭·채팅"),
    REPORT("REPORT", "신고·제재"),
    ERROR("ERROR", "오류"),
    OTHER("OTHER", "기타")
    ;

    private final String code;
    private final String desc;

    @Override
    public String getName() {
        return this.name();
    }

    @JsonCreator
    public static InquiryCategoryCode fromCode(String code) {
        return EnumUtils.fromCode(InquiryCategoryCode.class, code);
    }

    @Converter(autoApply = true)
    public static class InquiryCategoryCodeConverter extends BaseEnumConverter<InquiryCategoryCode, String> {
        public InquiryCategoryCodeConverter() {
            super(InquiryCategoryCode.class);
        }
    }
}
