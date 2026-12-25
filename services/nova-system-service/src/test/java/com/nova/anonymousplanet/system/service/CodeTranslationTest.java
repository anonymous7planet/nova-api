package com.nova.anonymousplanet.system.service;

import com.nova.anonymousplanet.core.exception.category.NotFoundException;
import com.nova.anonymousplanet.system.controller.v1.CodeController;
import com.nova.anonymousplanet.system.repository.CommonCodeRepository;
import com.nova.anonymousplanet.web.configuration.NovaLocaleAutoConfiguration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.context.support.StaticMessageSource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 시스템 코드(/v1/codes/enums) 이름 다국어 */
class CodeTranslationTest {

    private static final Pattern HANGUL = Pattern.compile("[가-힣]");

    private final NovaLocaleAutoConfiguration localeConfiguration = new NovaLocaleAutoConfiguration();
    private CodeService codeService;

    @BeforeEach
    void setUp() {
        codeService = codeService(localeConfiguration.messageSource());
    }

    @AfterEach
    void tearDown() {
        LocaleContextHolder.resetLocaleContext();
    }

    @ParameterizedTest(name = "{0} → {1}, {2}")
    @CsvSource({
            "ko, 직업카테고리, 학생",
            "en, Occupation, Student",
            "en-US, Occupation, Student",
            "ja, 職業, 学生",
            "zh, 职业, 学生",
            "fr, 직업카테고리, 학생"
    })
    @DisplayName("Accept-Language 언어로 이름이 나가고, code 와 name 은 그대로다")
    void translatedByRequestLanguage(String language, String title, String desc) throws Exception {
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new CodeController(codeService))
                .setLocaleResolver(localeConfiguration.localeResolver())
                .build();
        String student = "[?(@.name == 'STUDENT')]";

        mockMvc.perform(get("/v1/codes/enums/jobCategory").header("Accept-Language", language))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value(title))
                .andExpect(jsonPath("$.data.codes" + student + ".code").value("STUDENT"))
                .andExpect(jsonPath("$.data.codes" + student + ".desc").value(desc));
        mockMvc.perform(get("/v1/codes/enums").header("Accept-Language", language))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.jobCategory.title").value(title))
                .andExpect(jsonPath("$.data.jobCategory.codes" + student + ".desc").value(desc));
    }

    @ParameterizedTest(name = "{0} → {1}, {2}, {3}")
    @CsvSource({
            "ko, 이용서비스, 소개팅, 맞선",
            "en, Service, Dating, Matchmaking",
            "ja, 利用サービス, 恋活, お見合い",
            "zh, 使用服务, 约会交友, 相亲"
    })
    @DisplayName("이용 서비스는 소개팅·맞선으로 나가고, 코드 값은 그대로다")
    void serviceModeNames(String language, String title, String friend, String match) {
        LocaleContextHolder.setLocale(Locale.forLanguageTag(language));

        JsonNode serviceMode = json(codeService.getSpecificSystemCode("serviceMode"));

        assertThat(serviceMode.get("title").asString()).isEqualTo(title);
        Map<String, String> names = new TreeMap<>();
        serviceMode.get("codes").forEach(code -> names.put(code.get("code").asString(), code.get("desc").asString()));
        assertThat(names).containsOnlyKeys("NONE", "FRIEND", "MATCH_PENDING", "MATCH")
                .containsEntry("FRIEND", friend)
                .containsEntry("MATCH", match);
    }

    @Test
    @DisplayName("번역이 없으면 한국어 이름이 나간다")
    void fallsBackToKorean() {
        CodeService withoutTranslations = codeService(new StaticMessageSource());
        LocaleContextHolder.setLocale(Locale.ENGLISH);

        JsonNode gender = json(withoutTranslations.getSpecificSystemCode("gender"));

        assertThat(gender.get("title").asString()).isEqualTo("성별");
        assertThat(gender.get("codes").get(0).get("desc").asString()).isEqualTo("남성");
    }

    @Test
    @DisplayName("없는 코드 종류는 NotFoundException 이다")
    void unknownEnumName() {
        assertThatThrownBy(() -> codeService.getSpecificSystemCode("unknown")).isInstanceOf(NotFoundException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "ja", "zh"})
    @DisplayName("한글이 들어간 코드 이름은 모두 번역되어 있고, 쓰지 않는 번역 키는 없다")
    void translationsMatchCodes(String language) throws IOException {
        Properties translations = load(language);

        assertThat(new TreeSet<>(translations.stringPropertyNames())).isEqualTo(koreanTexts().keySet());
        assertThat(translations.values()).allSatisfy(text ->
                assertThat((String) text).isNotBlank().doesNotContainPattern(HANGUL));
    }

    /** 번역이 필요한 문구: 한국어 응답에서 한글이 들어간 이름 (키 → 한국어) */
    private Map<String, String> koreanTexts() {
        LocaleContextHolder.setLocale(Locale.KOREAN);
        Map<String, String> texts = new TreeMap<>();
        Set<String> enumNames = codeService.getAllSystemCodes().keySet();
        for (String enumName : enumNames) {
            JsonNode group = json(codeService.getSpecificSystemCode(enumName));
            texts.put("code." + enumName + ".title", group.get("title").asString());
            group.get("codes").forEach(code ->
                    texts.put("code." + enumName + "." + code.get("name").asString(), code.get("desc").asString()));
        }
        texts.values().removeIf(text -> !HANGUL.matcher(text).find());
        return texts;
    }

    private static Properties load(String language) throws IOException {
        Properties properties = new Properties();
        try (Reader reader = new InputStreamReader(
                CodeTranslationTest.class.getResourceAsStream("/i18n/messages_" + language + ".properties"),
                StandardCharsets.UTF_8)) {
            properties.load(reader);
        }
        return properties;
    }

    private static JsonNode json(Object value) {
        return JsonMapper.shared().valueToTree(value);
    }

    private static CodeService codeService(MessageSource messageSource) {
        CodeService service = new CodeService(
                mock(CommonCodeRepository.class), mock(ApplicationEventPublisher.class), messageSource);
        service.init();
        return service;
    }
}
