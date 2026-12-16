package com.nova.anonymousplanet.persistence.converter;

import com.nova.anonymousplanet.core.constant.*;
import jakarta.persistence.Converter;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.persistence.converter
 * fileName : CommonConverters
 * author : Jinhong Min
 * date : 2026-02-25
 * description :
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-02-25      Jinhong Min      최초 생성
 * ==============================================
 */
public class CommonConverters {

    @Converter(autoApply = true)
    public static class YesNoCodeConverter extends BaseEnumConverter<YesNoCode, String> {
        public YesNoCodeConverter() {
            super(YesNoCode.class);
        }
    }

    @Converter(autoApply = true)
    public static class UserStatusCodeConverter extends BaseEnumConverter<UserStatusCode, String> {
        public UserStatusCodeConverter() {
            super(UserStatusCode.class);
        }
    }

    @Converter(autoApply = true)
    public static class RoleCodeConverter extends BaseEnumConverter<UserRoleCode, String> {
        public RoleCodeConverter() {
            super(UserRoleCode.class);
        }
    }

    @Converter(autoApply = true)
    public static class NotificationTypeCodeConverter extends BaseEnumConverter<NotificationTypeCode, String> {
        public NotificationTypeCodeConverter() {
            super(NotificationTypeCode.class);
        }
    }

    @Converter(autoApply = true)
    public static class NotificationStatusCodeConverter extends BaseEnumConverter<NotificationStatusCode, String> {
        public NotificationStatusCodeConverter() {
            super(NotificationStatusCode.class);
        }
    }

    @Converter(autoApply = true)
    public static class LanguageCodeConverter extends BaseEnumConverter<LanguageCode, String> {
        public LanguageCodeConverter() {
            super(LanguageCode.class);
        }
    }

    @Converter(autoApply = true)
    public static class LoginProviderCodeConverter extends BaseEnumConverter<LoginProviderCode, String> {
        public LoginProviderCodeConverter() {
            super(LoginProviderCode.class);
        }
    }

    @Converter(autoApply = true)
    public static class GenderCodeConverter extends BaseEnumConverter<GenderCode, String> {
        public GenderCodeConverter() {
            super(GenderCode.class);
        }
    }

    @Converter(autoApply = true)
    public static class AdminRoleConverter extends BaseEnumConverter<AdminRoleCode, String> {
        public AdminRoleConverter() {
            super(AdminRoleCode.class);
        }
    }
}
