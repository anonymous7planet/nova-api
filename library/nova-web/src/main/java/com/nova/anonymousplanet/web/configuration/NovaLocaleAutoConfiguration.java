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


/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.web.configuration
 * fileName : NovaLocaleAutoConfiguration
 * author : Jinhong Min
 * date : 2025-12-02
 * description :
 * 언어 설정 (서블릿 앱 전용)
 * - localeResolver: {@link NovaLocaleResolver} (Accept-Language → 지원 언어 ko·en·ja·zh, 기본 한국어)
 * - messageSource: 서비스 메시지(classpath:i18n/messages) → 공통 메시지(classpath:i18n/nova/messages) 순서로 찾는다
 * Boot 기본 설정(WebMvc·MessageSource)보다 먼저 등록되어야 Boot 기본 빈 대신 이 빈이 쓰인다.
 * 서비스가 같은 이름의 빈을 직접 등록하면 그것을 쓴다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2025-12-02      Jinhong Min      최초 생성 (LocaleConfiguration)
 * 2026-12-10      Jinhong Min      auto-configuration으로 전환
 * 2026-12-11      Jinhong Min      메시지 파일 경로 수정, 서비스·공통 메시지 분리
 * ==============================================
 */
@AutoConfiguration(before = {WebMvcAutoConfiguration.class, MessageSourceAutoConfiguration.class})
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class NovaLocaleAutoConfiguration {

    /** 서비스 오류 메시지: 각 서비스의 src/main/resources/i18n/errors_<언어>.properties */
    public static final String SERVICE_ERRORS = "classpath:i18n/errors";
    /** 서비스 일반 메시지: 각 서비스의 src/main/resources/i18n/messages_<언어>.properties */
    public static final String SERVICE_MESSAGES = "classpath:i18n/messages";
    /** 공통 오류 메시지 (nova-core) */
    public static final String COMMON_ERRORS = "classpath:i18n/nova/errors";
    /** 공통 일반 메시지 (nova-core) */
    public static final String COMMON_MESSAGES = "classpath:i18n/nova/messages";

    /**
     * 빈 이름이 반드시 "localeResolver"여야 DispatcherServlet이 찾는다.
     */
    @Bean(name = DispatcherServlet.LOCALE_RESOLVER_BEAN_NAME)
    @ConditionalOnMissingBean(name = DispatcherServlet.LOCALE_RESOLVER_BEAN_NAME)
    public LocaleResolver localeResolver() {
        return new NovaLocaleResolver(); // 기본 언어 한국어, 지원 언어 ko·en·ja·zh
    }

    /**
     * MessageSource는 국제화(i18n) 메시지를 읽기 위한 스프링 Bean이다.
     * errors_<언어>.properties(오류), messages_<언어>.properties(일반)에서 메시지를 로드하여
     * Locale에 맞는 문구를 반환한다.
     * 빈 이름이 반드시 "messageSource"여야 ApplicationContext가 찾는다.
     */
    @Bean(name = AbstractApplicationContext.MESSAGE_SOURCE_BEAN_NAME)
    @ConditionalOnMissingBean(name = AbstractApplicationContext.MESSAGE_SOURCE_BEAN_NAME)
    public MessageSource messageSource() {
        ReloadableResourceBundleMessageSource ms = new ReloadableResourceBundleMessageSource();

        // 메시지를 찾을 수 없을 경우, 메시지 코드 자체를 반환
        ms.setUseCodeAsDefaultMessage(true);
        // 서비스 파일을 먼저 찾고, 없으면 공통 라이브러리(nova-core) 파일 (오류 errors_* / 일반 messages_*)
        ms.setBasenames(SERVICE_ERRORS, SERVICE_MESSAGES, COMMON_ERRORS, COMMON_MESSAGES);
        ms.setDefaultEncoding("UTF-8");
        // 요청 언어 파일에 없을 때 서버 OS 언어 파일로 넘어가지 않는다 (서버마다 결과가 달라지지 않도록)
        ms.setFallbackToSystemLocale(false);
        return ms;
    }
}
