package com.nova.anonymousplanet.core.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class RegexUtilsTest {

    @ParameterizedTest(name = "{0} -> {1}")
    @DisplayName("휴대폰 번호 규칙")
    @CsvSource({"01012345678, true", "0111234567, true", "01212345678, false", "010-1234-5678, false", "'', false"})
    void phone(String value, boolean expected) {
        assertThat(RegexUtils.isPhone(value)).isEqualTo(expected);
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @DisplayName("비밀번호는 대문자·소문자·숫자·특수문자를 모두 포함해야 한다")
    @CsvSource({"Abcdefg1!, true", "abcdefg1!, false", "ABCDEFG1!, false", "Abcdefgh!, false", "Abcdefg12, false", "Abc1!, false"})
    void password(String value, boolean expected) {
        assertThat(RegexUtils.isValidPassword(value)).isEqualTo(expected);
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @DisplayName("이메일은 도메인 형식까지 확인한다")
    @CsvSource({"a.b+c@mail.example.com, true", "a@b, false", "a@-.., false", "a@x..com, false", "plain, false"})
    void email(String value, boolean expected) {
        assertThat(RegexUtils.isEmailFormat(value)).isEqualTo(expected);
    }
}
