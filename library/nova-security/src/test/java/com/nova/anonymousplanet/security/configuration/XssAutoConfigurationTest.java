package com.nova.anonymousplanet.security.configuration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nova.anonymousplanet.core.configuration.NovaJacksonAutoConfiguration;
import com.nova.anonymousplanet.security.xss.HtmlCharacterEscapes;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.jackson.JacksonAutoConfiguration;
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
    @DisplayName("기본 ObjectMapper(Nova 설정)와 XSS용·원본 ObjectMapper가 모두 등록되고, 기본으로 주입되는 것은 Nova 설정이다")
    void defaultObjectMapperIsKept() {
        runner.run(context -> {
            assertThat(context).hasBean("objectMapper");
            assertThat(context).hasBean("xssObjectMapper");
            assertThat(context).hasBean("rawObjectMapper");
            assertThat(context.getBean(ObjectMapper.class)).isSameAs(context.getBean("objectMapper"));
        });
    }

    @Test
    @DisplayName("xssObjectMapper는 응답 문자열의 HTML 특수문자를 이스케이프한다")
    void xssObjectMapperEscapesHtml() {
        runner.run(context -> {
            ObjectMapper xss = context.getBean("xssObjectMapper", ObjectMapper.class);
            assertThat(xss.getFactory().getCharacterEscapes()).isInstanceOf(HtmlCharacterEscapes.class);
            assertThat(xss.writeValueAsString("<script>")).doesNotContain("<script>");
        });
    }

    @Test
    @DisplayName("AutoConfiguration.imports에 등록되어 있어 패키지 스캔 없이도 켜진다")
    void registeredInImportsFile() {
        assertThat(ImportCandidates.load(AutoConfiguration.class, getClass().getClassLoader()))
                .contains(XssAutoConfiguration.class.getName());
    }
}
