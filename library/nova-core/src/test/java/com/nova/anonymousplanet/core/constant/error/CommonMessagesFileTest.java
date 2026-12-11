package com.nova.anonymousplanet.core.constant.error;

import com.nova.anonymousplanet.core.i18n.NovaLocales;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.core.constant.error
 * fileName : CommonMessagesFileTest
 * author : Jinhong Min
 * date : 2026-12-11
 * description :
 * 공통 메시지 파일(nova-core i18n/nova)이 규칙을 지키는지 검증
 * - 공통 오류 번역(errors_en·ja·zh)이 CommonErrorCode 와 맞는다 (ErrorMessageFileVerifier)
 * - 입력값 오류 항목(violation.*) 문구가 모든 번역 파일에 있다
 * - 일반 메시지 파일(messages_*)이 지원 언어마다 있다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-11      Jinhong Min      최초 생성
 * ==============================================
 */
class CommonMessagesFileTest {

    private static final List<String> VIOLATION_KEYS = List.of("violation.required", "violation.required-header", "violation.invalid-format");

    @Test
    @DisplayName("공통 오류 번역 파일(en·ja·zh)이 CommonErrorCode 와 맞는다")
    void commonErrorTranslations() {
        List<String> violations = ErrorMessageFileVerifier.verify(CommonErrorCode.class, "COMMON", "i18n/nova/errors");
        assertEquals(List.of(), violations, () -> String.join(System.lineSeparator(), violations));
    }

    @Test
    @DisplayName("입력값 오류 항목 문구가 모든 번역 파일에 있다")
    void violationTexts() throws Exception {
        for (Locale locale : NovaLocales.SUPPORTED) {
            if (locale.equals(NovaLocales.DEFAULT)) continue;
            Properties errors = load("i18n/nova/errors_" + locale.toLanguageTag() + ".properties");
            assertThat(errors.stringPropertyNames()).as(locale.toString()).containsAll(VIOLATION_KEYS);
        }
    }

    @Test
    @DisplayName("오류(errors_*)·일반(messages_*) 파일이 지원 언어마다 있다")
    void filesForEverySupportedLanguage() throws Exception {
        for (String basename : List.of("i18n/nova/errors", "i18n/nova/messages")) {
            assertThat(load(basename + ".properties")).as(basename).isNotNull();
            for (Locale locale : NovaLocales.SUPPORTED) {
                assertThat(load(basename + "_" + locale.toLanguageTag() + ".properties")).as(basename + " " + locale).isNotNull();
            }
        }
    }

    private static Properties load(String path) throws Exception {
        try (InputStream in = CommonMessagesFileTest.class.getClassLoader().getResourceAsStream(path)) {
            assertThat(in).as(path + " 파일").isNotNull();
            Properties properties = new Properties();
            properties.load(new InputStreamReader(in, StandardCharsets.UTF_8));
            return properties;
        }
    }
}
