package com.nova.anonymousplanet.notification.constant;

import com.nova.anonymousplanet.core.constant.BaseEnum;
import com.nova.anonymousplanet.core.constant.BaseEnumVerifier;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 알림 서비스 전용 코드 Enum 형식 검사와 DB 변환기 검사
 */
class NotificationCodeEnumTest {

    @ParameterizedTest
    @ValueSource(classes = {NotificationStatusCode.class, NotificationTypeCode.class, SendStatusCode.class})
    @DisplayName("알림 코드 Enum은 형식 규칙(코드·설명·중복·fromCode)을 지킨다")
    @SuppressWarnings({"unchecked", "rawtypes"})
    void followsConvention(Class<?> enumType) {
        List<String> violations = BaseEnumVerifier.verify((Class) enumType);
        assertEquals(List.of(), violations, () -> String.join(System.lineSeparator(), violations));
    }

    @ParameterizedTest
    @ValueSource(classes = {NotificationStatusCode.class, NotificationTypeCode.class, SendStatusCode.class})
    @DisplayName("Enum 안에 autoApply 변환기가 있고, 코드 값으로 저장했다가 그대로 되돌린다")
    @SuppressWarnings("unchecked")
    void hasConverter(Class<?> enumType) throws Exception {
        Class<?> converterType = Arrays.stream(enumType.getDeclaredClasses())
                .filter(AttributeConverter.class::isAssignableFrom).findFirst().orElseThrow();
        assertThat(converterType.getAnnotation(Converter.class).autoApply()).isTrue();

        var converter = (AttributeConverter<Object, Object>) converterType.getDeclaredConstructor().newInstance();
        for (Object value : enumType.getEnumConstants()) {
            Object code = converter.convertToDatabaseColumn(value);
            assertThat(code).isEqualTo(((BaseEnum<?>) value).getCode());
            assertThat(converter.convertToEntityAttribute(code)).isEqualTo(value);
        }
        assertThat(converter.convertToDatabaseColumn(null)).isNull();
    }
}
