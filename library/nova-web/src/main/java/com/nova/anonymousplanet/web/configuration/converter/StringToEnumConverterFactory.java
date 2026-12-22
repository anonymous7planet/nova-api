package com.nova.anonymousplanet.web.configuration.converter;

import com.nova.anonymousplanet.core.constant.BaseEnum;
import org.springframework.core.convert.converter.Converter;
import org.springframework.core.convert.converter.ConverterFactory;
import org.springframework.util.StringUtils;

import java.util.Arrays;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.web.configuration.converter
 * fileName : StringToEnumConverterFactory
 * author : Jinhong Min
 * date : 2026-03-01
 * description :
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-03-01      Jinhong Min      최초 생성
 * ==============================================
 */
public class StringToEnumConverterFactory implements ConverterFactory<String, Enum<? extends BaseEnum>> {
    @Override
    public <T extends Enum<? extends BaseEnum>> Converter<String, T> getConverter(Class<T> targetType) {
        return new StringToEnumConverter<>(targetType);
    }

    /**
     * 실제 변환 로직을 담당하는 내부 정적 클래스
     */
    private static final class StringToEnumConverter<T extends Enum<? extends BaseEnum>> implements Converter<String, T> {

        private final Class<T> enumType;

        public StringToEnumConverter(Class<T> enumType) {
            this.enumType = enumType;
        }

        @Override
        public T convert(String source) {
            if (!StringUtils.hasText(source)) {
                return null;
            }

            // 코드가 숫자 타입이어도 찾을 수 있도록 문자열로 바꿔 비교합니다.
            // Enum 상수 중 BaseEnum.getCode() 값이 입력값과 일치하는 것을 찾습니다.
            // 대소문자 구분이 필요 없다면 source.trim().toUpperCase() 등을 고려하세요.
            return Arrays.stream(enumType.getEnumConstants())
                    .filter(e -> String.valueOf(((BaseEnum) e).getCode()).equals(source.trim()))
                    .findFirst()
                    .orElseThrow(() -> new IllegalArgumentException(
                            String.format("Invalid Enum code [%s] for type [%s]", source, enumType.getSimpleName())
                    ));
        }
    }
}
