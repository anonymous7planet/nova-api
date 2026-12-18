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
 * fileName : NotificationTypeCode
 * author : Jinhong Min
 * date : 2026-02-04
 * description : 알림 서비스 전용 코드. DB 변환기를 이 Enum 안에 둔다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-02-04      Jinhong Min      최초 생성
 * 2026-12-18      Jinhong Min      nova-core에서 알림 서비스로 이동, DB 변환기 포함
 * ==============================================
 */
@Getter
@RequiredArgsConstructor
public enum NotificationTypeCode implements BaseEnum<String> {

    EMAIL("EMAIL", "이메일"),
    PUSH("PUSH", "푸시"),
    SMS("SMS", "문자 메시지")
    ;

    private final String code;
    private final String desc;

    @Override
    public String getName() {
        return this.name();
    }

    @JsonCreator
    public static NotificationTypeCode fromCode(String code) {
        return EnumUtils.fromCode(NotificationTypeCode.class, code);
    }

    @Converter(autoApply = true)
    public static class NotificationTypeCodeConverter extends BaseEnumConverter<NotificationTypeCode, String> {
        public NotificationTypeCodeConverter() {
            super(NotificationTypeCode.class);
        }
    }
}
