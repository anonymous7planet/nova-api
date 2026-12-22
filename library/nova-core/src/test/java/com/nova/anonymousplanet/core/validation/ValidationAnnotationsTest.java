package com.nova.anonymousplanet.core.validation;

import com.nova.anonymousplanet.core.constant.YesNoCode;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;

/** 재사용 검증 어노테이션 (@Password, @PhoneNumber, @AgreedYes) */
class ValidationAnnotationsTest {

    record Request(@Password String password, @PhoneNumber String phoneNumber, @AgreedYes YesNoCode agreed) {
    }

    record CustomMessage(@AgreedYes(message = "{violation.isTermsAgreed.must-agree}") YesNoCode terms) {
    }

    private static final ValidatorFactory FACTORY = Validation.buildDefaultValidatorFactory();
    private static final Validator VALIDATOR = FACTORY.getValidator();

    @AfterAll
    static void close() {
        FACTORY.close();
    }

    /** 위반한 항목과 문구 키 ("항목=키") */
    private static List<String> violations(Object request) {
        return VALIDATOR.validate(request).stream()
                .map(v -> v.getPropertyPath() + "=" + v.getMessageTemplate())
                .sorted()
                .toList();
    }

    @Test
    @DisplayName("규칙에 맞는 값과 null 은 통과한다 (필수 여부는 @NotBlank·@NotNull 이 따로 검사)")
    void valid() {
        assertThat(violations(new Request("Password1!", "01012345678", YesNoCode.YES))).isEmpty();
        assertThat(violations(new Request("Pass1!ab", null, null))).isEmpty();                   // 8자
        assertThat(violations(new Request("Password1!" + "a".repeat(15), null, null))).isEmpty(); // 25자
        assertThat(violations(new Request(null, null, null))).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"Shrt1!a", "password1!", "PASSWORD1!", "Password!!", "Password12", "Password1!Password1!Password1!", "비밀번호Aa1!"})
    @DisplayName("@Password: 7자, 26자 이상, 대문자·소문자·숫자·특수문자 중 하나라도 없으면 위반 하나만 나온다")
    void password(String password) {
        assertThat(violations(new Request(password, null, null))).containsExactly("password={violation.password.format}");
    }

    @ParameterizedTest
    @ValueSource(strings = {"0101234567", "01612345678", "01912345678"})
    @DisplayName("@PhoneNumber: 010·011·016~019 로 시작하는 10~11자리 숫자는 통과")
    void phoneValid(String phone) {
        assertThat(violations(new Request(null, phone, null))).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"010-1234-5678", "01212345678", "0101234", "02012345678", "abc"})
    @DisplayName("@PhoneNumber: 형식이 다르면 위반")
    void phoneInvalid(String phone) {
        assertThat(violations(new Request(null, phone, null))).containsExactly("phoneNumber={violation.phoneNumber.format}");
    }

    @Test
    @DisplayName("@AgreedYes: N 이면 위반, 문구는 기본 키 또는 message 로 준 키")
    void agreedYes() {
        assertThat(violations(new Request(null, null, YesNoCode.NO))).containsExactly("agreed={violation.must-agree}");
        assertThat(violations(new CustomMessage(YesNoCode.NO))).containsExactly("terms={violation.isTermsAgreed.must-agree}");
        assertThat(violations(new CustomMessage(YesNoCode.YES))).isEmpty();
    }

    @Test
    @DisplayName("기본 문구 키는 4개 언어 파일에 모두 있다")
    void defaultMessagesTranslated() throws Exception {
        for (String language : List.of("ko", "en", "ja", "zh")) {
            Properties properties = new Properties();
            try (InputStream in = getClass().getResourceAsStream("/i18n/nova/errors_" + language + ".properties");
                 InputStreamReader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                properties.load(reader);
            }
            assertThat(properties).as(language)
                    .containsKeys("violation.password.format", "violation.phoneNumber.format", "violation.must-agree");
        }
    }

    @Test
    @DisplayName("위반 객체에서 어노테이션 종류를 확인할 수 있다")
    void annotationType() {
        ConstraintViolation<Request> violation = VALIDATOR.validate(new Request(null, null, YesNoCode.NO)).iterator().next();
        assertThat(violation.getConstraintDescriptor().getAnnotation()).isInstanceOf(AgreedYes.class);
    }
}
