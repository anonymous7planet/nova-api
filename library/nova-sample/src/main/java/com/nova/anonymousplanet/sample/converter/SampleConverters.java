package com.nova.anonymousplanet.sample.converter;

import com.nova.anonymousplanet.persistence.converter.BaseEnumConverter;
import com.nova.anonymousplanet.sample.constant.BloodTypeCode;
import com.nova.anonymousplanet.sample.constant.EducationLevelCode;
import com.nova.anonymousplanet.sample.constant.JobCategoryCode;
import com.nova.anonymousplanet.sample.constant.LoginProviderCode;
import com.nova.anonymousplanet.sample.constant.MbtiCode;
import com.nova.anonymousplanet.sample.constant.ReligionCode;
import com.nova.anonymousplanet.sample.constant.ServiceModeCode;
import jakarta.persistence.Converter;

/**
 * 예시 코드 Enum을 DB에 코드 값으로 저장하는 변환기.
 * 엔티티에 따로 붙일 필요 없다. (SampleJpaAutoConfiguration이 JPA에 등록)
 */
public class SampleConverters {

    @Converter(autoApply = true)
    public static class BloodTypeCodeConverter extends BaseEnumConverter<BloodTypeCode, String> {
        public BloodTypeCodeConverter() {
            super(BloodTypeCode.class);
        }
    }

    @Converter(autoApply = true)
    public static class EduCationLevelCodeConverter extends BaseEnumConverter<EducationLevelCode, String> {
        public EduCationLevelCodeConverter() {
            super(EducationLevelCode.class);
        }
    }

    @Converter(autoApply = true)
    public static class JobCategoryCodeConverter extends BaseEnumConverter<JobCategoryCode, String> {
        public JobCategoryCodeConverter() {
            super(JobCategoryCode.class);
        }
    }

    @Converter(autoApply = true)
    public static class LoginProviderCodeConverter extends BaseEnumConverter<LoginProviderCode, String> {
        protected LoginProviderCodeConverter() {
            super(LoginProviderCode.class);
        }
    }

    @Converter(autoApply = true)
    public static class MbtiCodeConverter extends BaseEnumConverter<MbtiCode, String> {
        protected MbtiCodeConverter() {
            super(MbtiCode.class);
        }
    }

    @Converter(autoApply = true)
    public static class ReligionCodeConverter extends BaseEnumConverter<ReligionCode, String> {
        public ReligionCodeConverter() {
            super(ReligionCode.class);
        }
    }

    @Converter(autoApply = true)
    public static class ServiceModeCodeConverter extends BaseEnumConverter<ServiceModeCode, String> {
        public ServiceModeCodeConverter() {
            super(ServiceModeCode.class);
        }
    }
}
