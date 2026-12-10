package com.nova.anonymousplanet.logging.configuration;

import com.nova.anonymousplanet.logging.filter.ReactiveMdcWebFilter;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.context.annotation.ImportCandidates;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.context.runner.ReactiveWebApplicationContextRunner;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.boot.web.servlet.FilterRegistrationBean;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.logging.configuration
 * fileName : NovaLoggingAutoConfigurationTest
 * author : Jinhong Min
 * date : 2026-12-10
 * description :
 * 로그 추적 필터가 앱 종류(서블릿·리액티브·웹 아님)에 맞게 켜지는지 검증
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-10      Jinhong Min      최초 생성
 * ==============================================
 */
class NovaLoggingAutoConfigurationTest {

    private static final AutoConfigurations LOGGING = AutoConfigurations.of(
            NovaLoggingServletAutoConfiguration.class,
            NovaLoggingReactiveAutoConfiguration.class);

    @Test
    @DisplayName("서블릿 앱: trace·MDC·MDC 정리 필터 3개를 등록하고 리액티브 필터는 등록하지 않는다")
    void servletApplication() {
        new WebApplicationContextRunner()
                .withConfiguration(LOGGING)
                .withPropertyValues("spring.application.name=nova-test-service")
                .run(context -> {
                    assertThat(context).hasBean("traceFilterRegistration");
                    assertThat(context).hasBean("mdcFilterRegistration");
                    assertThat(context).hasBean("mdcClearFilterRegistration");
                    assertThat(context.getBeansOfType(FilterRegistrationBean.class)).hasSize(3);
                    assertThat(context).doesNotHaveBean(ReactiveMdcWebFilter.class);
                });
    }

    @Test
    @DisplayName("서블릿 앱: 서비스가 같은 이름의 필터 빈을 직접 등록하면 그것을 쓴다")
    void servletCustomFilterWins() {
        FilterRegistrationBean<?> custom = new FilterRegistrationBean<>();
        new WebApplicationContextRunner()
                .withConfiguration(LOGGING)
                .withBean("mdcFilterRegistration", FilterRegistrationBean.class, () -> custom)
                .run(context -> assertThat(context.getBean("mdcFilterRegistration")).isSameAs(custom));
    }

    @Test
    @DisplayName("리액티브 앱(게이트웨이 등): ReactiveMdcWebFilter만 등록한다")
    void reactiveApplication() {
        new ReactiveWebApplicationContextRunner()
                .withConfiguration(LOGGING)
                .run(context -> {
                    assertThat(context).hasSingleBean(ReactiveMdcWebFilter.class);
                    assertThat(context).doesNotHaveBean(FilterRegistrationBean.class);
                });
    }

    @Test
    @DisplayName("웹 앱이 아니면(배치 등) 아무 필터도 등록하지 않는다")
    void nonWebApplication() {
        new ApplicationContextRunner()
                .withConfiguration(LOGGING)
                .run(context -> {
                    assertThat(context).doesNotHaveBean(FilterRegistrationBean.class);
                    assertThat(context).doesNotHaveBean(ReactiveMdcWebFilter.class);
                });
    }

    @Test
    @DisplayName("AutoConfiguration.imports에 등록되어 있어 패키지 스캔 없이도 켜진다")
    void registeredInImportsFile() {
        assertThat(ImportCandidates.load(AutoConfiguration.class, getClass().getClassLoader())).contains(
                NovaLoggingServletAutoConfiguration.class.getName(),
                NovaLoggingReactiveAutoConfiguration.class.getName());
    }
}
