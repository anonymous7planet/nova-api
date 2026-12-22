package com.nova.anonymousplanet.auth.validation;

import com.nova.anonymousplanet.auth.dto.v1.UserAuthDto;
import com.nova.anonymousplanet.web.configuration.NovaLocaleAutoConfiguration;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.boot.validation.autoconfigure.ValidationAutoConfiguration;
import org.springframework.context.i18n.LocaleContextHolder;

import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 운영과 같은 자동 설정(검증 + 메시지 파일)으로 검증 문구가 요청 언어로 나오는지 확인한다.
 * 요청 언어는 NovaLocaleResolver 가 Accept-Language 로 정하고 LocaleContextHolder 에 담는다.
 */
class ValidationMessageLocaleTest {

    private final WebApplicationContextRunner runner = new WebApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(ValidationAutoConfiguration.class, NovaLocaleAutoConfiguration.class));

    @AfterEach
    void reset() {
        LocaleContextHolder.resetLocaleContext();
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', value = {
            "ko | 이메일은 필수입니다. | 비밀번호는 72자 이하로 입력해주세요.",
            "en | Email is required. | Password must be 72 characters or fewer.",
            "ja | メールアドレスは必須です。 | パスワードは72文字以内で入力してください。",
            "zh | 电子邮箱为必填项。 | 密码不能超过72个字符。"
    })
    @DisplayName("검증 문구가 요청 언어로 나오고 {max} 자리에 한도가 들어간다")
    void localized(String language, String emailRequired, String passwordSize) {
        runner.run(context -> {
            LocaleContextHolder.setLocale(Locale.forLanguageTag(language));
            Validator validator = context.getBean(Validator.class);

            Set<String> messages = validator.validate(new UserAuthDto.LoginRequest("", "a".repeat(73), null)).stream()
                    .map(ConstraintViolation::getMessage).collect(Collectors.toSet());

            assertThat(messages).containsExactlyInAnyOrder(emailRequired, passwordSize);
        });
    }
}
