package com.nova.anonymousplanet.persistence.converter;

import com.nova.anonymousplanet.core.constant.*;
import jakarta.persistence.Converter;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.persistence.converter
 * fileName : CommonConverters
 * author : Jinhong Min
 * date : 2026-02-25
 * description : 공통 코드 Enum(nova-core)의 DB 변환기. 코드 값으로 저장한다(autoApply).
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
    public static class UserRoleCodeConverter extends BaseEnumConverter<UserRoleCode, String> {
        public UserRoleCodeConverter() {
            super(UserRoleCode.class);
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
    public static class AdminRoleCodeConverter extends BaseEnumConverter<AdminRoleCode, String> {
        public AdminRoleCodeConverter() {
            super(AdminRoleCode.class);
        }
    }
}
