package com.nova.anonymousplanet.sample.constant;

import com.nova.anonymousplanet.core.constant.BaseEnumVerifier;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 예시 코드 Enum(nova-sample) 형식 검사
 */
class SampleCodeEnumTest {

    @ParameterizedTest
    @ValueSource(classes = {BloodTypeCode.class, EducationLevelCode.class, JobCategoryCode.class,
            MbtiCode.class, ReligionCode.class, ServiceModeCode.class,
            BodyTypeCode.class, HobbyCode.class, SpecialtyCode.class, IncomeRangeCode.class, MaritalStatusCode.class,
            MarriagePlanCode.class, SiblingOrderCode.class})
    @DisplayName("예시 코드 Enum은 형식 규칙(코드·설명·중복·fromCode)을 지킨다")
    @SuppressWarnings({"unchecked", "rawtypes"})
    void followsConvention(Class<?> enumType) {
        List<String> violations = BaseEnumVerifier.verify((Class) enumType);
        assertEquals(List.of(), violations, () -> String.join(System.lineSeparator(), violations));
    }
}
