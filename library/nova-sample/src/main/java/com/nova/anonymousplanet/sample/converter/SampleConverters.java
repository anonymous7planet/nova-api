package com.nova.anonymousplanet.sample.converter;

import com.nova.anonymousplanet.sample.constant.SpecialtyCode;
import com.nova.anonymousplanet.persistence.converter.BaseEnumConverter;
import com.nova.anonymousplanet.sample.constant.BloodTypeCode;
import com.nova.anonymousplanet.sample.constant.BodyTypeCode;
import com.nova.anonymousplanet.sample.constant.EducationLevelCode;
import com.nova.anonymousplanet.sample.constant.HobbyCode;
import com.nova.anonymousplanet.sample.constant.IncomeRangeCode;
import com.nova.anonymousplanet.sample.constant.JobCategoryCode;
import com.nova.anonymousplanet.sample.constant.MaritalStatusCode;
import com.nova.anonymousplanet.sample.constant.MarriagePlanCode;
import com.nova.anonymousplanet.sample.constant.MbtiCode;
import com.nova.anonymousplanet.sample.constant.ReligionCode;
import com.nova.anonymousplanet.sample.constant.ServiceModeCode;
import com.nova.anonymousplanet.sample.constant.SiblingOrderCode;
import jakarta.persistence.Converter;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.sample.converter
 * fileName : SampleConverters
 * author : Jinhong Min
 * date : 2026-12-15
 * description :
 * 예시 코드 Enum을 DB에 코드 값으로 저장하는 변환기.
 * 엔티티에 따로 붙일 필요 없다. (SampleJpaAutoConfiguration이 JPA에 등록)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-15      Jinhong Min      최초 생성
 * ==============================================
 */
public class SampleConverters {

    @Converter(autoApply = true)
    public static class BloodTypeCodeConverter extends BaseEnumConverter<BloodTypeCode, String> {
        public BloodTypeCodeConverter() {
            super(BloodTypeCode.class);
        }
    }

    @Converter(autoApply = true)
    public static class EducationLevelCodeConverter extends BaseEnumConverter<EducationLevelCode, String> {
        public EducationLevelCodeConverter() {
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

    @Converter(autoApply = true)
    public static class BodyTypeCodeConverter extends BaseEnumConverter<BodyTypeCode, String> {
        public BodyTypeCodeConverter() {
            super(BodyTypeCode.class);
        }
    }

    @Converter(autoApply = true)
    public static class IncomeRangeCodeConverter extends BaseEnumConverter<IncomeRangeCode, String> {
        public IncomeRangeCodeConverter() {
            super(IncomeRangeCode.class);
        }
    }

    @Converter(autoApply = true)
    public static class MaritalStatusCodeConverter extends BaseEnumConverter<MaritalStatusCode, String> {
        public MaritalStatusCodeConverter() {
            super(MaritalStatusCode.class);
        }
    }

    @Converter(autoApply = true)
    public static class MarriagePlanCodeConverter extends BaseEnumConverter<MarriagePlanCode, String> {
        public MarriagePlanCodeConverter() {
            super(MarriagePlanCode.class);
        }
    }

    @Converter(autoApply = true)
    public static class SiblingOrderCodeConverter extends BaseEnumConverter<SiblingOrderCode, String> {
        public SiblingOrderCodeConverter() {
            super(SiblingOrderCode.class);
        }
    }

    @Converter(autoApply = true)
    public static class HobbyCodeConverter extends BaseEnumConverter<HobbyCode, String> {
        public HobbyCodeConverter() {
            super(HobbyCode.class);
        }
    }

    @Converter(autoApply = true)
    public static class SpecialtyCodeConverter extends BaseEnumConverter<SpecialtyCode, String> {
        public SpecialtyCodeConverter() {
            super(SpecialtyCode.class);
        }
    }
}
