package com.nova.anonymousplanet.security.configuration;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.json.JsonMapper;
import com.nova.anonymousplanet.core.configuration.NovaJacksonAutoConfiguration;
import com.nova.anonymousplanet.security.xss.HtmlCharacterEscapes;
import com.nova.anonymousplanet.security.xss.PlainTextSerializer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.boot.context.annotation.ImportCandidates;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.security.configuration
 * fileName : XssAutoConfigurationTest
 * author : Jinhong Min
 * date : 2026-12-10
 * description :
 * XSS용 ObjectMapper auto-configuration 등록과 등록 순서 검증
 * - XSS·원본 ObjectMapper가 추가되어도 기본 ObjectMapper(Nova 설정)가 사라지지 않아야 한다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-10      Jinhong Min      최초 생성
 * ==============================================
 */
class XssAutoConfigurationTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(
                    XssAutoConfiguration.class,          // 일부러 앞에 둬도 순서 지정으로 뒤에 처리되어야 한다
                    NovaJacksonAutoConfiguration.class,
                    JacksonAutoConfiguration.class));

    @Test
    @DisplayName("Boot 기본 JsonMapper와 XSS용·원본 매퍼가 모두 등록되고, 타입으로 주입되는 것은 Boot 기본 매퍼다")
    void defaultMapperIsKept() {
        runner.run(context -> {
            assertThat(context).hasBean("xssObjectMapper");
            assertThat(context).hasBean("rawObjectMapper");
            JsonMapper injected = context.getBean(JsonMapper.class); // XSS·원본 매퍼는 타입 주입 후보가 아니다
            assertThat(injected).isNotSameAs(context.getBean("xssObjectMapper"))
                    .isNotSameAs(context.getBean("rawObjectMapper"));
        });
    }

    @Test
    @DisplayName("XSS·원본 매퍼도 Nova 공통 설정(날짜 형식)을 따른다")
    void mappersFollowNovaSettings() {
        runner.run(context -> {
            JsonMapper raw = context.getBean("rawObjectMapper", JsonMapper.class);
            assertThat(raw.writeValueAsString(java.time.LocalDateTime.of(2026, 12, 14, 9, 0)))
                    .isEqualTo("\"2026-12-14 09:00:00\"");
            assertThat(raw.writeValueAsString("<b>")).isEqualTo("\"<b>\"");
        });
    }

    @Test
    @DisplayName("xssObjectMapper는 응답 문자열의 HTML 특수문자를 이스케이프한다")
    void xssObjectMapperEscapesHtml() {
        runner.run(context -> {
            JsonMapper xss = context.getBean("xssObjectMapper", JsonMapper.class);
            assertThat(((tools.jackson.core.json.JsonFactory) xss.tokenStreamFactory()).getCharacterEscapes()).isInstanceOf(HtmlCharacterEscapes.class);
            assertThat(xss.writeValueAsString("<script>")).doesNotContain("<script>");
        });
    }

    @Test
    @DisplayName("PlainTextSerializer 를 붙인 필드는 HTML 특수문자를 그대로 내보내고, 따옴표·줄바꿈은 올바른 JSON 이 된다")
    void plainTextField() {
        record Texts(@JsonSerialize(using = PlainTextSerializer.class) String plain, String escaped) {
        }
        runner.run(context -> {
            JsonMapper xss = context.getBean("xssObjectMapper", JsonMapper.class);
            String text = "a&b <i> \"q\" 'x' \\ 줄\n바꿈 😀";
            JsonNode json = context.getBean(JsonMapper.class).readTree(xss.writeValueAsString(new Texts(text, "a&b")));
            assertThat(json.get("plain").asString()).isEqualTo(text);
            assertThat(json.get("escaped").asString()).isEqualTo("a&amp;b");
            assertThat(xss.writeValueAsString(new Texts(null, null))).contains("null").doesNotContain("\"null\"");
        });
    }

    @Test
    @DisplayName("AutoConfiguration.imports에 등록되어 있어 패키지 스캔 없이도 켜진다")
    void registeredInImportsFile() {
        assertThat(ImportCandidates.load(AutoConfiguration.class, getClass().getClassLoader()))
                .contains(XssAutoConfiguration.class.getName());
    }
}
