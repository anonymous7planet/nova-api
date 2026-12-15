package com.nova.anonymousplanet.web.configuration.converter;

import com.nova.anonymousplanet.core.constant.YesNoCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.convert.converter.Converter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class StringToEnumConverterFactoryTest {

    @Test
    @DisplayName("코드로 Enum을 찾고, 빈 값은 null, 없는 코드는 예외")
    void convert() {
        Converter<String, YesNoCode> converter = new StringToEnumConverterFactory().getConverter(YesNoCode.class);
        YesNoCode first = YesNoCode.values()[0];

        assertThat(converter.convert(" " + first.getCode() + " ")).isSameAs(first);
        assertThat(converter.convert(" ")).isNull();
        assertThatThrownBy(() -> converter.convert("없는코드")).isInstanceOf(IllegalArgumentException.class);
    }
}
