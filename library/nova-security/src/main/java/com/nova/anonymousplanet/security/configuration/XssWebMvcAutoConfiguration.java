package com.nova.anonymousplanet.security.configuration;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.security.configuration
 * fileName : XssWebMvcAutoConfiguration
 * author : Jinhong Min
 * date : 2026-02-23
 * description :
 * MVC 응답(JSON)에 XSS 이스케이프를 적용한다 (서블릿 앱 전용)
 * - Jackson 메시지 컨버터의 ObjectMapper를 xssObjectMapper({@link XssAutoConfiguration})로 바꾼다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-02-23      Jinhong Min      최초 생성 (XssWebMvcConfiguration)
 * 2026-12-10      Jinhong Min      auto-configuration으로 전환
 * ==============================================
 */
@AutoConfiguration(after = XssAutoConfiguration.class)
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ConditionalOnBean(name = "xssObjectMapper")
public class XssWebMvcAutoConfiguration implements WebMvcConfigurer {

    private final ObjectMapper xssObjectMapper;

    // 수동 생성자를 통해 Qualifier를 확실하게 주입
    public XssWebMvcAutoConfiguration(@Qualifier("xssObjectMapper") ObjectMapper xssObjectMapper) {
        this.xssObjectMapper = xssObjectMapper;
    }

    @Override
    public void extendMessageConverters(List<HttpMessageConverter<?>> converters) {
        // 기존 컨버터 중 Jackson 컨버터를 찾아 우리가 만든 xssObjectMapper로 교체합니다.
        converters.stream()
                .filter(MappingJackson2HttpMessageConverter.class::isInstance)
                .map(MappingJackson2HttpMessageConverter.class::cast)
                .forEach(converter -> converter.setObjectMapper(xssObjectMapper));
    }
}
