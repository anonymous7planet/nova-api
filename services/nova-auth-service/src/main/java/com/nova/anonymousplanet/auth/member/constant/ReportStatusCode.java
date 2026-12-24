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
 * fileName : ReportStatusCode
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 회원 신고 처리 상태. 한 번 처리하면 바꾸지 않는다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
@Getter
@RequiredArgsConstructor
public enum ReportStatusCode implements BaseEnum<String> {

    RECEIVED("RECEIVED", "접수"),
    REVIEWED("REVIEWED", "확정 대기"),
    ACCEPTED("ACCEPTED", "확정"),
    REJECTED("REJECTED", "기각")
    ;

    private final String code;
    private final String desc;

    @Override
    public String getName() {
        return this.name();
    }

    @JsonCreator
    public static ReportStatusCode fromCode(String code) {
        return EnumUtils.fromCode(ReportStatusCode.class, code);
    }

    @Converter(autoApply = true)
    public static class ReportStatusCodeConverter extends BaseEnumConverter<ReportStatusCode, String> {
        public ReportStatusCodeConverter() {
            super(ReportStatusCode.class);
        }
    }
}
