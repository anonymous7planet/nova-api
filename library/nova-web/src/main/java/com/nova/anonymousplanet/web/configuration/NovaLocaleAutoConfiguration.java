package com.nova.anonymousplanet.web.configuration;

import com.nova.anonymousplanet.web.locale.NovaLocaleResolver;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.autoconfigure.context.MessageSourceAutoConfiguration;
import org.springframework.boot.autoconfigure.web.servlet.WebMvcAutoConfiguration;
import org.springframework.context.MessageSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.support.AbstractApplicationContext;
import org.springframework.context.support.ReloadableResourceBundleMessageSource;
import org.springframework.web.servlet.DispatcherServlet;
import org.springframework.web.servlet.LocaleResolver;

import java.util.Locale;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.web.configuration
 * fileName : NovaLocaleAutoConfiguration
 * author : Jinhong Min
 * date : 2025-12-02
 * description :
 * 언어 설정 (서블릿 앱 전용)
 * - localeResolver: {@link NovaLocaleResolver} (기본 언어 한국어)
 * - messageSource: classpath:i18n/messages
 * Boot 기본 설정(WebMvc·MessageSource)보다 먼저 등록되어야 Boot 기본 빈 대신 이 빈이 쓰인다.
 * 서비스가 같은 이름의 빈을 직접 등록하면 그것을 쓴다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2025-12-02      Jinhong Min      최초 생성 (LocaleConfiguration)
 * 2026-12-10      Jinhong Min      auto-configuration으로 전환
 * ==============================================
 */
@AutoConfiguration(before = {WebMvcAutoConfiguration.class, MessageSourceAutoConfiguration.class})
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class NovaLocaleAutoConfiguration {

    /**
     * 빈 이름이 반드시 "localeResolver"여야 DispatcherServlet이 찾는다.
     */
    @Bean(name = DispatcherServlet.LOCALE_RESOLVER_BEAN_NAME)
    @ConditionalOnMissingBean(name = DispatcherServlet.LOCALE_RESOLVER_BEAN_NAME)
    public LocaleResolver localeResolver() {
        NovaLocaleResolver resolver = new NovaLocaleResolver();
        resolver.setDefaultLocale(Locale.KOREA);
        return resolver;
    }

    /**
     * MessageSource는 국제화(i18n) 메시지를 읽기 위한 스프링 Bean이다.
     * messages.properties, messages_ko.properties 등에서 메시지를 로드하여
     * Locale에 맞는 문구를 반환한다.
     * 빈 이름이 반드시 "messageSource"여야 ApplicationContext가 찾는다.
     */
    @Bean(name = AbstractApplicationContext.MESSAGE_SOURCE_BEAN_NAME)
    @ConditionalOnMissingBean(name = AbstractApplicationContext.MESSAGE_SOURCE_BEAN_NAME)
    public MessageSource messageSource() {
        ReloadableResourceBundleMessageSource ms = new ReloadableResourceBundleMessageSource();

        // 메시지를 찾을 수 없을 경우, 메시지 코드 자체를 반환
        ms.setUseCodeAsDefaultMessage(true);
        // 메시지 파일의 기본 경로 설정
        ms.setBasename("classpath:i18n/messages");
        ms.setDefaultEncoding("UTF-8");
        return ms;
    }
}
