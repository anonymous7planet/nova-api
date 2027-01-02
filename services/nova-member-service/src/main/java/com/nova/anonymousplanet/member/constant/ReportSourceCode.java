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
 * fileName : ReportSourceCode
 * author : Jinhong Min
 * date : 2027-01-02
 * description : 신고가 생긴 곳 (친구찾기·소개팅·맞선)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2027-01-02      Jinhong Min      최초 생성
 * ==============================================
 */
@Getter
@RequiredArgsConstructor
public enum ReportSourceCode implements BaseEnum<String> {

    FRIEND("FRIEND", "친구찾기"),
    DATE("DATE", "소개팅"),
    MATCH("MATCH", "맞선")
    ;

    private final String code;
    private final String desc;

    @Override
    public String getName() {
        return this.name();
    }

    @JsonCreator
    public static ReportSourceCode fromCode(String code) {
        return EnumUtils.fromCode(ReportSourceCode.class, code);
    }

    @Converter(autoApply = true)
    public static class ReportSourceCodeConverter extends BaseEnumConverter<ReportSourceCode, String> {
        public ReportSourceCodeConverter() {
            super(ReportSourceCode.class);
        }
    }
}
