package com.nova.anonymousplanet.web.configuration;

import com.nova.anonymousplanet.web.configuration.converter.StringToEnumConverterFactory;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.format.FormatterRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.web.configuration
 * fileName : NovaWebMvcAutoConfiguration
 * author : Jinhong Min
 * date : 2026-03-01
 * description :
 * MVC 공통 설정 (서블릿 앱 전용)
 * - 쿼리 파라미터·경로 변수의 문자열을 BaseEnum 코드로 찾아 Enum으로 바꾼다 ({@link StringToEnumConverterFactory})
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-03-01      Jinhong Min      최초 생성 (WebConfiguration)
 * 2026-12-10      Jinhong Min      auto-configuration으로 전환
 * ==============================================
 */
@AutoConfiguration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class NovaWebMvcAutoConfiguration implements WebMvcConfigurer {

    @Override
    public void addFormatters(FormatterRegistry registry) {
        // String -> Enum 변환기 등록
        registry.addConverterFactory(new StringToEnumConverterFactory());
    }
}
