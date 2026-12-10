package com.nova.anonymousplanet.core.configuration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nova.anonymousplanet.core.util.JsonUtils;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.jackson.JacksonAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import java.time.LocalDateTime;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.core.configuration
 * fileName : NovaJacksonAutoConfigurationTest
 * author : Jinhong Min
 * date : 2026-12-10
 * description :
 * Nova 공통 ObjectMapper·JsonUtils auto-configuration 검증
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-10      Jinhong Min      최초 생성
 * ==============================================
 */
class NovaJacksonAutoConfigurationTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(JacksonAutoConfiguration.class, NovaJacksonAutoConfiguration.class));

    record Sample(String name, LocalDateTime createdAt) {
    }

    @Test
    @DisplayName("Spring Boot 기본 ObjectMapper 대신 Nova 설정(날짜 형식 yyyy-MM-dd HH:mm:ss, 모르는 필드 허용)이 하나만 등록된다")
    void novaObjectMapperReplacesDefault() {
        runner.run(context -> {
            assertThat(context.getBeansOfType(ObjectMapper.class)).hasSize(1);
            ObjectMapper mapper = context.getBean(ObjectMapper.class);

            String json = mapper.writeValueAsString(new Sample("nova", LocalDateTime.of(2026, 12, 10, 9, 30, 0)));
            assertThat(json).contains("\"createdAt\":\"2026-12-10 09:30:00\"");

            Map<?, ?> parsed = mapper.readValue("{\"name\":\"nova\",\"unknown\":1}", Map.class);
            assertThat(parsed.get("name")).isEqualTo("nova");
        });
    }

    @Test
    @DisplayName("JsonUtils가 등록되어 정적 메서드가 스프링의 ObjectMapper를 사용한다")
    void jsonUtilsUsesSpringObjectMapper() {
        runner.run(context -> {
            assertThat(context).hasSingleBean(JsonUtils.class);
            assertThat(JsonUtils.getMapper()).isSameAs(context.getBean(ObjectMapper.class));
        });
    }

    @Test
    @DisplayName("서비스가 ObjectMapper를 직접 등록하면 그것을 쓰고, JsonUtils도 그것을 사용한다")
    void customObjectMapperWins() {
        ObjectMapper custom = new ObjectMapper();
        runner.withBean("customObjectMapper", ObjectMapper.class, () -> custom)
                .run(context -> {
                    assertThat(context.getBeansOfType(ObjectMapper.class)).hasSize(1);
                    assertThat(context.getBean(ObjectMapper.class)).isSameAs(custom);
                    assertThat(JsonUtils.getMapper()).isSameAs(custom);
                });
    }
}
