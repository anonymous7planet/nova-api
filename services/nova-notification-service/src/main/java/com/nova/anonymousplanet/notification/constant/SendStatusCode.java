package com.nova.anonymousplanet.notification.constant;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.nova.anonymousplanet.core.constant.BaseEnum;
import com.nova.anonymousplanet.core.util.EnumUtils;
import com.nova.anonymousplanet.persistence.converter.BaseEnumConverter;
import jakarta.persistence.Converter;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.notification.constant
 * fileName : SendStatusCode
 * author : Jinhong Min
 * date : 2025-11-17
 * description : 발송 결과(성공·실패). 현재 사용하는 곳은 없다. 나중에 필요할 때 쓰도록 남겨 둔다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2025-11-17      Jinhong Min      최초 생성
 * 2026-12-18      Jinhong Min      BaseEnum 형식으로 통일, DB 변환기를 BaseEnumConverter로 변경
 * ==============================================
 */
@Getter
@RequiredArgsConstructor
public enum SendStatusCode implements BaseEnum<String> {

    SUCCESS("S", "성공"),
    FAIL("F", "실패")
    ;

    private final String code;
    private final String desc;

    @Override
    public String getName() {
        return this.name();
    }

    @JsonCreator
    public static SendStatusCode fromCode(String code) {
        return EnumUtils.fromCode(SendStatusCode.class, code);
    }

    @Converter(autoApply = true)
    public static class SendStatusCodeConverter extends BaseEnumConverter<SendStatusCode, String> {
        public SendStatusCodeConverter() {
            super(SendStatusCode.class);
        }
    }
}
