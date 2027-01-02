package com.nova.anonymousplanet.member.constant;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.nova.anonymousplanet.core.constant.BaseEnum;
import com.nova.anonymousplanet.core.util.EnumUtils;
import com.nova.anonymousplanet.persistence.converter.BaseEnumConverter;
import jakarta.persistence.Converter;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 반려 사유 분류 (기능정의서 F-03). 단계·반려 종류와의 짝은 관리자 화면이 맞춘다
 */
@Getter
@RequiredArgsConstructor
public enum RejectCategoryCode implements BaseEnum<String> {

    FACE_NOT_VISIBLE("FACE_NOT_VISIBLE", "얼굴이 안 보임"),
    NICKNAME("NICKNAME", "닉네임 문제"),
    INTRODUCTION_SHORT("INTRODUCTION_SHORT", "자기소개 부족"),
    PHOTO_REQUIREMENT("PHOTO_REQUIREMENT", "사진 장수·증명사진 기준 미달"),
    INFO_MISMATCH("INFO_MISMATCH", "입력 정보가 빠졌거나 서로 다름"),
    FALSE_INFO("FALSE_INFO", "거짓 정보"),
    CONTACT_AD("CONTACT_AD", "연락처·광고 반복"),
    INAPPROPRIATE_PHOTO("INAPPROPRIATE_PHOTO", "노출·폭력 등 부적절한 사진"),
    STOLEN_PHOTO("STOLEN_PHOTO", "다른 사람의 사진 사용"),
    BANNED_HISTORY("BANNED_HISTORY", "영구 정지 이력"),
    FORGED_DOCUMENT("FORGED_DOCUMENT", "서류 위조"),
    MARRIED("MARRIED", "혼인 중으로 확인"),
    OTHER("OTHER", "기타");

    private final String code;
    private final String desc;

    @Override
    public String getName() {
        return this.name();
    }

    @JsonCreator
    public static RejectCategoryCode fromCode(String code) {
        return EnumUtils.fromCode(RejectCategoryCode.class, code);
    }

    @Converter(autoApply = true)
    public static class RejectCategoryCodeConverter extends BaseEnumConverter<RejectCategoryCode, String> {
        public RejectCategoryCodeConverter() {
            super(RejectCategoryCode.class);
        }
    }
}
