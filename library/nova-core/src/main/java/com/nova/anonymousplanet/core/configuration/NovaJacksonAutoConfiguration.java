package com.nova.anonymousplanet.core.configuration;

import com.nova.anonymousplanet.core.util.JsonUtils;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.cfg.DateTimeFeature;
import tools.jackson.databind.ext.javatime.deser.LocalDateTimeDeserializer;
import tools.jackson.databind.ext.javatime.ser.LocalDateTimeSerializer;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.module.SimpleModule;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.core.configuration
 * fileName : NovaJacksonAutoConfiguration
 * author : Jinhong Min
 * date : 2026-03-10
 * description :
 * Nova 공통 JSON(Jackson 3 JsonMapper) 설정과 JsonUtils 등록
 * - 날짜 형식 yyyy-MM-dd HH:mm:ss, 모르는 필드·빈 객체 허용
 * - Spring Boot 가 만드는 JsonMapper 에 Nova 설정을 덧입힌다(JsonMapperBuilderCustomizer).
 *   서비스가 JsonMapper 를 직접 등록하면 Boot 기본 매퍼 대신 그것을 쓴다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-03-10      Jinhong Min      최초 생성
 * 2026-12-10      Jinhong Min      auto-configuration으로 전환 (JacksonConfiguration → NovaJacksonAutoConfiguration), JsonUtils 빈 등록 이동
 * 2026-12-14      Jinhong Min      Spring Boot 4 / Jackson 3 전환: ObjectMapper 직접 생성 대신 JsonMapperBuilderCustomizer
 * ==============================================
 */
@AutoConfiguration(before = JacksonAutoConfiguration.class)
@ConditionalOnClass(JsonMapper.class)
public class NovaJacksonAutoConfiguration {

    public static final String DATETIME_FORMAT = "yyyy-MM-dd HH:mm:ss";

    @Bean
    @ConditionalOnMissingBean(name = "novaJsonMapperBuilderCustomizer")
    public JsonMapperBuilderCustomizer novaJsonMapperBuilderCustomizer() {
        return builder -> applyNovaDefaults(builder);
    }

    /**
     * Nova 공통 JSON 규칙. 스프링 밖(JsonUtils 예비 매퍼 등)에서도 같은 규칙을 쓰도록 공개한다.
     */
    public static JsonMapper.Builder applyNovaDefaults(JsonMapper.Builder builder) {
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern(DATETIME_FORMAT);
        return builder
                .disable(SerializationFeature.FAIL_ON_EMPTY_BEANS)
                .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES) // DTO에 없는 필드가 들어와도 에러 내지 않음
                .disable(DateTimeFeature.WRITE_DATES_AS_TIMESTAMPS)          // 날짜를 배열이 아닌 문자열로
                .addModule(new SimpleModule("nova-datetime")
                        .addSerializer(LocalDateTime.class, new LocalDateTimeSerializer(formatter))
                        .addDeserializer(LocalDateTime.class, new LocalDateTimeDeserializer(formatter)));
    }

    /**
     * 정적 메서드(JsonUtils.toJson 등)에서 스프링이 만든 JsonMapper를 쓰도록 연결한다.
     */
    @Bean
    @ConditionalOnMissingBean
    public JsonUtils jsonUtils(JsonMapper jsonMapper) {
        return new JsonUtils(jsonMapper);
    }
}
