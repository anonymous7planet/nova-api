package com.nova.anonymousplanet.core.configuration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.fasterxml.jackson.datatype.jsr310.deser.LocalDateTimeDeserializer;
import com.fasterxml.jackson.datatype.jsr310.ser.LocalDateTimeSerializer;
import com.nova.anonymousplanet.core.util.JsonUtils;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.jackson.JacksonAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;

import java.time.format.DateTimeFormatter;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.core.configuration
 * fileName : NovaJacksonAutoConfiguration
 * author : Jinhong Min
 * date : 2026-03-10
 * description :
 * Nova 공통 JSON(ObjectMapper) 설정과 JsonUtils 등록
 * - 날짜 형식 yyyy-MM-dd HH:mm:ss, 모르는 필드·빈 객체 허용
 * - Spring Boot 기본 ObjectMapper보다 먼저 등록되어 기본값을 대신한다. 서비스가 ObjectMapper를 직접 등록하면 그것을 쓴다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-03-10      Jinhong Min      최초 생성
 * 2026-12-10      Jinhong Min      auto-configuration으로 전환 (JacksonConfiguration → NovaJacksonAutoConfiguration), JsonUtils 빈 등록 이동
 * ==============================================
 */
@AutoConfiguration(before = JacksonAutoConfiguration.class)
@ConditionalOnClass({ObjectMapper.class, Jackson2ObjectMapperBuilder.class})
public class NovaJacksonAutoConfiguration {

    private static final String DATETIME_FORMAT = "yyyy-MM-dd HH:mm:ss";

    @Bean
    @Primary
    @ConditionalOnMissingBean(ObjectMapper.class)
    public ObjectMapper objectMapper(Jackson2ObjectMapperBuilder builder) {
        return builder
                .failOnEmptyBeans(false)
                .failOnUnknownProperties(false) // DTO에 없는 필드가 들어와도 에러 내지 않음 (유연성)
                .featuresToDisable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS) // 날짜를 배열이 아닌 문자열로 포맷팅
                .modules(new JavaTimeModule()) // LocalDateTime 지원
                .serializers(new LocalDateTimeSerializer(DateTimeFormatter.ofPattern(DATETIME_FORMAT)))
                .deserializers(new LocalDateTimeDeserializer(DateTimeFormatter.ofPattern(DATETIME_FORMAT)))
                .build();
    }

    /**
     * 정적 메서드(JsonUtils.toJson 등)에서 스프링이 만든 ObjectMapper를 쓰도록 연결한다.
     */
    @Bean
    @ConditionalOnMissingBean
    public JsonUtils jsonUtils(ObjectMapper objectMapper) {
        return new JsonUtils(objectMapper);
    }
}
