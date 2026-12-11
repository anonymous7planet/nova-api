package com.nova.anonymousplanet.core.i18n;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.core.i18n
 * fileName : NovaLocalesTest
 * author : Jinhong Min
 * date : 2026-12-11
 * description :
 * Accept-Language 값에서 지원 언어(ko·en·ja·zh) 하나를 고르는 규칙 검증
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-11      Jinhong Min      최초 생성
 * ==============================================
 */
class NovaLocalesTest {

    @ParameterizedTest(name = "{0} → {1}")
    @CsvSource(delimiter = '|', value = {
            "ko-KR                     | ko",
            "en                        | en",
            "en-US                     | en",
            "en-GB,en;q=0.9            | en",
            "ja-JP                     | ja",
            "zh-CN                     | zh",
            "zh-Hans-CN                | zh",
            "zh-TW                     | zh",
            "fr-FR,ja;q=0.8,en;q=0.5   | ja",
            "en;q=0.3,zh;q=0.9         | zh",
    })
    @DisplayName("지원 언어 중 가장 알맞은 언어를 고른다 (q 값 순서, 지역 코드는 버림)")
    void resolvesSupportedLanguage(String header, String expected) {
        assertThat(NovaLocales.resolve(header)).isEqualTo(Locale.forLanguageTag(expected));
    }

    @ParameterizedTest(name = "\"{0}\" → ko")
    @NullAndEmptySource
    @ValueSource(strings = {"  ", "fr", "de-DE,es;q=0.8", "***invalid***", "en;q=abc"})
    @DisplayName("헤더가 없거나, 지원하지 않는 언어뿐이거나, 형식이 잘못되면 한국어")
    void fallsBackToKorean(String header) {
        assertThat(NovaLocales.resolve(header)).isEqualTo(NovaLocales.DEFAULT).isEqualTo(Locale.KOREAN);
    }
}
