package com.nova.anonymousplanet.member.constant;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.nova.anonymousplanet.core.constant.BaseEnum;
import com.nova.anonymousplanet.core.util.EnumUtils;
import com.nova.anonymousplanet.persistence.converter.BaseEnumConverter;
import jakarta.persistence.Converter;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.constant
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

    SPAM("SPAM", "스팸·광고", 1),
    ABUSE("ABUSE", "욕설·비속어", 1),
    THREAT("THREAT", "위협", 3),
    SEXUAL_HARASSMENT("SEXUAL_HARASSMENT", "성희롱", 3),
    FAKE_PROFILE("FAKE_PROFILE", "가짜 프로필", 2),
    MONEY_SCAM("MONEY_SCAM", "금전 요구·사기", 3),
    SOLICITATION("SOLICITATION", "영업·종교 권유", 2),
    OTHER("OTHER", "기타", 0)
    ;

    private final String code;
    private final String desc;
    /** 신고가 확정됐을 때의 위반 점수. OTHER 는 1차 검토자가 1~3점을 정한다 */
    private final int points;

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
