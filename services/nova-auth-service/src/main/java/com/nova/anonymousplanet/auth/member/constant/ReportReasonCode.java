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
 * fileName : ReportReasonCode
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 회원 신고 사유
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
@Getter
@RequiredArgsConstructor
public enum ReportReasonCode implements BaseEnum<String> {

    SPAM("SPAM", "스팸·광고"),
    ABUSE("ABUSE", "욕설·비속어"),
    THREAT("THREAT", "위협"),
    SEXUAL_HARASSMENT("SEXUAL_HARASSMENT", "성희롱"),
    FAKE_PROFILE("FAKE_PROFILE", "가짜 프로필"),
    OTHER("OTHER", "기타")
    ;

    private final String code;
    private final String desc;

    @Override
    public String getName() {
        return this.name();
    }

    @JsonCreator
    public static ReportReasonCode fromCode(String code) {
        return EnumUtils.fromCode(ReportReasonCode.class, code);
    }

    @Converter(autoApply = true)
    public static class ReportReasonCodeConverter extends BaseEnumConverter<ReportReasonCode, String> {
        public ReportReasonCodeConverter() {
            super(ReportReasonCode.class);
        }
    }
}
