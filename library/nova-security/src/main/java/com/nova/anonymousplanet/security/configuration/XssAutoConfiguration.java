package com.nova.anonymousplanet.security.configuration;

import com.nova.anonymousplanet.security.xss.HtmlCharacterEscapes;
import com.nova.anonymousplanet.security.xss.XssRaw;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import tools.jackson.core.json.JsonFactory;
import tools.jackson.databind.json.JsonMapper;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.security.configuration
 * fileName : XssAutoConfiguration
 * author : Jinhong Min
 * date : 2026-02-23
 * description :
 * XSS 용 JSON 매퍼 두 개를 등록한다.
 * - xssObjectMapper : 문자열의 HTML 특수문자(< > & " ')를 이스케이프한다. MVC 응답에만 쓴다(XssWebMvcAutoConfiguration).
 * - rawObjectMapper : 이스케이프하지 않는 원본 매퍼. @XssRaw 로 주입받는다.
 * 둘 다 Spring Boot 기본 JsonMapper 와 같은 설정(JsonMapperBuilderCustomizer 전부, Nova 날짜 형식 포함)을 따른다.
 * 타입만으로는 주입되지 않게(defaultCandidate = false) 해서, JsonMapper 를 타입으로 받는 곳은 Boot 기본 매퍼를 받는다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-02-23      Jinhong Min      최초 생성
 * 2026-12-10      Jinhong Min      AutoConfiguration.imports에 등록 (그동안 패키지 스캔으로만 켜지고 있었음),
 *                                   기본 ObjectMapper 결정(@ConditionalOnMissingBean) 뒤에 등록되도록 JacksonAutoConfiguration 이후로 순서 지정
 * 2026-12-14      Jinhong Min      Spring Boot 4 / Jackson 3 전환: JsonMapper + JsonFactory 의 characterEscapes, 타입 주입 후보에서 제외
 * ==============================================
 */
@AutoConfiguration(after = JacksonAutoConfiguration.class)
@ConditionalOnClass({HtmlCharacterEscapes.class, JsonMapper.class})
public class XssAutoConfiguration {

    @Bean(name = "xssObjectMapper", defaultCandidate = false)
    public JsonMapper xssObjectMapper(ObjectProvider<JsonMapperBuilderCustomizer> customizers) {
        JsonFactory escapingFactory = JsonFactory.builder()
                .characterEscapes(new HtmlCharacterEscapes()) // 모든 문자열 값의 HTML 특수문자 이스케이프
                .build();
        return customize(JsonMapper.builder(escapingFactory), customizers);
    }

    @Bean(name = "rawObjectMapper", defaultCandidate = false)
    @XssRaw
    public JsonMapper rawObjectMapper(ObjectProvider<JsonMapperBuilderCustomizer> customizers) {
        return customize(JsonMapper.builder(), customizers);
    }

    private static JsonMapper customize(JsonMapper.Builder builder, ObjectProvider<JsonMapperBuilderCustomizer> customizers) {
        customizers.orderedStream().forEach(customizer -> customizer.customize(builder));
        return builder.build();
    }
}

// 예: 에디터 HTML 처럼 이스케이프하면 안 되는 필드
//public record NoticeResponseEntity(
//        String title, // 자동 이스케이프 됨
//
//        @JsonRawValue // 에디터 HTML은 이스케이프를 건너뛰고 원본(Raw)으로 출력
//        String content
//) {}
