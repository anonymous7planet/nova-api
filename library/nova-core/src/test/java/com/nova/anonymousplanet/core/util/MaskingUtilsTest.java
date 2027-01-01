package com.nova.anonymousplanet.core.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class MaskingUtilsTest {

    @ParameterizedTest(name = "{0} -> {1}")
    @DisplayName("휴대폰 번호는 형식이 달라도 가운데 번호를 남기지 않는다")
    @CsvSource({
            "01012345678, 010-****-5678",
            "010-1234-5678, 010-****-5678",
            "010 1234 5678, 010-****-5678",
            "010.1234.5678, 010-****-5678",
            "+82-10-1234-5678, ****5678",
            "+821012345678, ****5678",
            "1234567, ****"
    })
    void phone(String input, String expected) {
        assertThat(MaskingUtils.phone(input)).isEqualTo(expected);
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @DisplayName("이메일은 ID가 짧거나 형식이 달라도 원본을 남기지 않는다")
    @CsvSource({
            "gemini@google.com, ge****@google.com",
            "ab@x.com, a****@x.com",
            "a@x.com, ****@x.com",
            "not-an-email, ****",
            "a@b@c.com, ****"
    })
    void email(String input, String expected) {
        assertThat(MaskingUtils.email(input)).isEqualTo(expected);
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @DisplayName("이름은 한 글자여도 가린다")
    @CsvSource({"김, *", "홍길, 홍*", "홍길동, 홍*동", "남궁민수, 남**수"})
    void name(String input, String expected) {
        assertThat(MaskingUtils.name(input)).isEqualTo(expected);
    }

    @Test
    @DisplayName("값이 없으면 빈 문자열")
    void empty() {
        assertThat(MaskingUtils.phone(null)).isEmpty();
        assertThat(MaskingUtils.email(" ")).isEmpty();
        assertThat(MaskingUtils.name(null)).isEmpty();
    }

    @Test
    @DisplayName("띄어쓰기가 있는 이름은 단어마다 첫 글자만 보인다")
    void nameWithSpaces() {
        assertThat(MaskingUtils.name("John Smith")).isEqualTo("J*** S****");
        assertThat(MaskingUtils.name("山田太郎")).isEqualTo("山**郎");
        assertThat(MaskingUtils.name("王偉")).isEqualTo("王*");
    }
}
