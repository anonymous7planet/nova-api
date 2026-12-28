package com.nova.anonymousplanet.security.configuration;

import com.nova.anonymousplanet.core.dto.InternalPayload;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.http.converter.autoconfigure.ServerHttpMessageConvertersCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.converter.json.JacksonJsonHttpMessageConverter;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.security.configuration
 * fileName : XssWebMvcAutoConfiguration
 * author : Jinhong Min
 * date : 2026-02-23
 * description :
 * MVC 응답(JSON)에 XSS 이스케이프를 적용한다 (서블릿 앱 전용)
 * - 서버(MVC) 응답용 Jackson JSON 컨버터를 xssObjectMapper({@link XssAutoConfiguration})를 쓰는 컨버터로 바꾼다.
 * - 서비스끼리만 주고받는 응답({@link InternalPayload})은 원래 값으로 보낸다.
 * - 클라이언트용 컨버터(Feign·RestClient)는 건드리지 않는다 → 서비스 간 통신은 원본 그대로.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-02-23      Jinhong Min      최초 생성 (XssWebMvcConfiguration)
 * 2026-12-10      Jinhong Min      auto-configuration으로 전환
 * 2026-12-14      Jinhong Min      Spring Boot 4 / Jackson 3 전환: ServerHttpMessageConvertersCustomizer 로 서버 컨버터만 교체
 * 2026-12-28      Jinhong Min      InternalPayload 응답은 이스케이프하지 않음
 * ==============================================
 */
@AutoConfiguration(after = XssAutoConfiguration.class)
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ConditionalOnClass(ServerHttpMessageConvertersCustomizer.class)
@ConditionalOnBean(name = "xssObjectMapper")
public class XssWebMvcAutoConfiguration {

    @Bean
    public ServerHttpMessageConvertersCustomizer xssServerHttpMessageConvertersCustomizer(
            @Qualifier("xssObjectMapper") JsonMapper xssObjectMapper,
            @Qualifier("rawObjectMapper") JsonMapper rawObjectMapper) {
        // 다른 커스터마이저가 JSON 컨버터를 정한 뒤(목록 완성 시점)에 교체한다
        return builder -> builder.configureMessageConvertersList(converters -> replaceJsonConverter(converters, xssObjectMapper, rawObjectMapper));
    }

    static void replaceJsonConverter(List<HttpMessageConverter<?>> converters, JsonMapper xssObjectMapper, JsonMapper rawObjectMapper) {
        // Jackson 3 컨버터는 매퍼를 바꿀 수 없으므로, 같은 자리에 xssObjectMapper 를 쓰는 컨버터를 새로 넣는다
        for (int i = 0; i < converters.size(); i++) {
            if (converters.get(i) instanceof JacksonJsonHttpMessageConverter) {
                JacksonJsonHttpMessageConverter converter = new JacksonJsonHttpMessageConverter(xssObjectMapper);
                // 서비스끼리 주고받는 응답은 바꾸지 않는다. 받은 서비스가 화면에 내보낼 때 바꾼다
                converter.registerMappersForType(InternalPayload.class, mappers -> mappers.put(MediaType.APPLICATION_JSON, rawObjectMapper));
                converters.set(i, converter);
            }
        }
    }
}
