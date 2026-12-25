package com.nova.anonymousplanet.system.constant;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.nova.anonymousplanet.core.constant.BaseEnum;
import com.nova.anonymousplanet.core.util.EnumUtils;
import com.nova.anonymousplanet.persistence.converter.BaseEnumConverter;
import jakarta.persistence.Converter;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.system.constant
 * fileName : FaqCategoryCode
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 자주 묻는 질문(FAQ)의 분류
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
@Getter
@RequiredArgsConstructor
public enum FaqCategoryCode implements BaseEnum<String> {

    SERVICE("SERVICE", "서비스 소개"),
    ACCOUNT("ACCOUNT", "가입·계정"),
    MATCHING("MATCHING", "매칭"),
    SAFETY("SAFETY", "안전·신고"),
    OTHER("OTHER", "기타")
    ;

    private final String code;
    private final String desc;

    @Override
    public String getName() {
        return this.name();
    }

    @JsonCreator
    public static FaqCategoryCode fromCode(String code) {
        return EnumUtils.fromCode(FaqCategoryCode.class, code);
    }

    @Converter(autoApply = true)
    public static class FaqCategoryCodeConverter extends BaseEnumConverter<FaqCategoryCode, String> {
        public FaqCategoryCodeConverter() {
            super(FaqCategoryCode.class);
        }
    }
}
