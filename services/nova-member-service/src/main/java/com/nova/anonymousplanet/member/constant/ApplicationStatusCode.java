package com.nova.anonymousplanet.member.constant;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.nova.anonymousplanet.core.constant.BaseEnum;
import com.nova.anonymousplanet.core.util.EnumUtils;
import com.nova.anonymousplanet.persistence.converter.BaseEnumConverter;
import jakarta.persistence.Converter;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** 승인 신청의 상태. ESCALATED 는 회원에게는 심사 중(WAITING)으로 보인다 */
@Getter
@RequiredArgsConstructor
public enum ApplicationStatusCode implements BaseEnum<String> {

    WAITING("WAITING", "심사 대기"),
    ESCALATED("ESCALATED", "관리자 확인 중"),
    APPROVED("APPROVED", "승인"),
    REJECTED("REJECTED", "반려"),
    CANCELLED("CANCELLED", "신청 취소");

    private final String code;
    private final String desc;

    @Override
    public String getName() {
        return this.name();
    }

    @JsonCreator
    public static ApplicationStatusCode fromCode(String code) {
        return EnumUtils.fromCode(ApplicationStatusCode.class, code);
    }

    @Converter(autoApply = true)
    public static class DbConverter extends BaseEnumConverter<ApplicationStatusCode, String> {
        public DbConverter() {
            super(ApplicationStatusCode.class);
        }
    }
}
