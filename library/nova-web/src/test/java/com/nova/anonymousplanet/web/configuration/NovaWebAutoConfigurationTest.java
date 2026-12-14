package com.nova.anonymousplanet.web.configuration;

import com.nova.anonymousplanet.core.constant.YesNoCode;
import com.nova.anonymousplanet.web.filter.SwaggerKeyFilter;
import com.nova.anonymousplanet.web.handler.AsyncBaseExceptionHandler;
import com.nova.anonymousplanet.web.locale.NovaLocaleResolver;
import io.swagger.v3.oas.models.OpenAPI;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.context.MessageSourceAutoConfiguration;
import org.springframework.boot.autoconfigure.context.PropertyPlaceholderAutoConfiguration;
import org.springframework.boot.http.converter.autoconfigure.HttpMessageConvertersAutoConfiguration;
import org.springframework.boot.autoconfigure.task.TaskExecutionAutoConfiguration;
import org.springframework.boot.webmvc.autoconfigure.WebMvcAutoConfiguration;
import org.springframework.boot.context.annotation.ImportCandidates;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.MessageSource;
import org.springframework.context.support.ReloadableResourceBundleMessageSource;
import org.springframework.core.convert.ConversionService;
import org.springframework.core.task.TaskDecorator;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.scheduling.annotation.AsyncConfigurer;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.web.servlet.LocaleResolver;
import org.springframework.web.servlet.i18n.FixedLocaleResolver;

import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.web.configuration
 * fileName : NovaWebAutoConfigurationTest
 * author : Jinhong Min
 * date : 2026-12-10
 * description :
 * nova-web auto-configuration(언어·MVC·비동기·Swagger)이 조건에 맞게 켜지고,
 * Boot 기본 설정보다 우선하며, 서비스가 직접 등록한 빈은 덮어쓰지 않는지 검증
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-10      Jinhong Min      최초 생성
 * ==============================================
 */
class NovaWebAutoConfigurationTest {

    @Nested
    @DisplayName("언어 설정 (NovaLocaleAutoConfiguration)")
    class Locale_ {

        private final WebApplicationContextRunner runner = new WebApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(
                        NovaLocaleAutoConfiguration.class,
                        WebMvcAutoConfiguration.class,
                        MessageSourceAutoConfiguration.class,
                        HttpMessageConvertersAutoConfiguration.class,
                        PropertyPlaceholderAutoConfiguration.class));

        @Test
        @DisplayName("Boot 기본 빈 대신 NovaLocaleResolver와 i18n MessageSource를 쓴다")
        void novaBeansWinOverBootDefaults() {
            runner.run(context -> {
                assertThat(context.getBean("localeResolver")).isInstanceOf(NovaLocaleResolver.class);
                assertThat(context.getBean("messageSource")).isInstanceOf(ReloadableResourceBundleMessageSource.class);
            });
        }

        @Test
        @DisplayName("Accept-Language 에서 지원 언어(ko·en·ja·zh) 하나를 고르고, 없으면 한국어 (게이트웨이와 같은 규칙)")
        void resolveLocale() {
            runner.run(context -> {
                LocaleResolver resolver = context.getBean("localeResolver", LocaleResolver.class);

                MockHttpServletRequest english = new MockHttpServletRequest();
                english.addHeader("Accept-Language", "en-US,en;q=0.9");
                assertThat(resolver.resolveLocale(english)).isEqualTo(Locale.ENGLISH);

                MockHttpServletRequest chinese = new MockHttpServletRequest();
                chinese.addHeader("Accept-Language", "zh-Hans-CN");
                assertThat(resolver.resolveLocale(chinese)).isEqualTo(Locale.CHINESE);

                MockHttpServletRequest unsupported = new MockHttpServletRequest();
                unsupported.addHeader("Accept-Language", "fr");
                assertThat(resolver.resolveLocale(unsupported)).isEqualTo(Locale.KOREAN);

                MockHttpServletRequest oldHeader = new MockHttpServletRequest();
                oldHeader.addHeader("X-Locale", "ja"); // 예전 헤더는 더 이상 읽지 않는다
                assertThat(resolver.resolveLocale(oldHeader)).isEqualTo(Locale.KOREAN);

                assertThat(resolver.resolveLocale(new MockHttpServletRequest())).isEqualTo(Locale.KOREAN);
            });
        }

        @Test
        @DisplayName("오류(i18n/nova/errors)·일반(i18n/nova/messages) 메시지 파일을 읽고, 파일이 없는 언어는 서버 OS 언어로 넘어가지 않는다")
        void readsCommonMessages() {
            runner.run(context -> {
                MessageSource messageSource = context.getBean(MessageSource.class);
                assertThat(messageSource.getMessage("error.COMMON-400-06", null, Locale.ENGLISH))
                        .isEqualTo("A required request value is missing.");
                assertThat(messageSource.getMessage("error.COMMON-400-06", null, Locale.JAPANESE))
                        .isEqualTo("必須のリクエスト値がありません。");
                assertThat(messageSource.getMessage("error.COMMON-400-06", null, Locale.CHINESE))
                        .isEqualTo("缺少必填的请求值。");
                assertThat(messageSource.getMessage("error.COMMON-400-06", null, "기본", Locale.FRENCH))
                        .isEqualTo("기본");
            });
        }

        @Test
        @DisplayName("메시지가 없으면 코드 자체를 돌려준다")
        void messageSourceUsesCodeAsDefault() {
            runner.run(context -> assertThat(context.getBean(MessageSource.class)
                    .getMessage("not.exist.code", null, Locale.KOREA)).isEqualTo("not.exist.code"));
        }

        @Test
        @DisplayName("서비스가 localeResolver를 직접 등록하면 그것을 쓴다")
        void customLocaleResolverWins() {
            FixedLocaleResolver custom = new FixedLocaleResolver(Locale.US);
            runner.withBean("localeResolver", LocaleResolver.class, () -> custom)
                    .run(context -> assertThat(context.getBean("localeResolver")).isSameAs(custom));
        }

        @Test
        @DisplayName("웹 앱이 아니면 등록하지 않는다")
        void notWebApplication() {
            new ApplicationContextRunner()
                    .withConfiguration(AutoConfigurations.of(NovaLocaleAutoConfiguration.class))
                    .run(context -> assertThat(context).doesNotHaveBean(NovaLocaleResolver.class));
        }
    }

    @Nested
    @DisplayName("MVC 설정 (NovaWebMvcAutoConfiguration)")
    class WebMvc {

        @Test
        @DisplayName("쿼리 파라미터 문자열을 BaseEnum 코드로 Enum에 바꾼다")
        void stringToBaseEnum() {
            new WebApplicationContextRunner()
                    .withConfiguration(AutoConfigurations.of(
                            NovaWebMvcAutoConfiguration.class,
                            WebMvcAutoConfiguration.class,
                            HttpMessageConvertersAutoConfiguration.class,
                            PropertyPlaceholderAutoConfiguration.class))
                    .run(context -> {
                        ConversionService conversionService = context.getBean("mvcConversionService", ConversionService.class);
                        assertThat(conversionService.convert("Y", YesNoCode.class)).isEqualTo(YesNoCode.YES);
                        assertThat(conversionService.convert("N", YesNoCode.class)).isEqualTo(YesNoCode.NO);
                    });
        }
    }

    @Nested
    @DisplayName("비동기 설정 (NovaAsyncAutoConfiguration)")
    class Async {

        private final ApplicationContextRunner runner = new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(
                        NovaAsyncAutoConfiguration.class,
                        TaskExecutionAutoConfiguration.class));

        @Test
        @DisplayName("taskExecutor 스레드 풀을 등록하고 Boot 기본 실행기는 만들지 않는다")
        void taskExecutorReplacesBootDefault() {
            runner.run(context -> {
                ThreadPoolTaskExecutor executor = context.getBean("taskExecutor", ThreadPoolTaskExecutor.class);
                assertThat(executor.getCorePoolSize()).isEqualTo(10);
                assertThat(executor.getMaxPoolSize()).isEqualTo(50);
                assertThat(executor.getQueueCapacity()).isEqualTo(100);
                assertThat(executor.getThreadNamePrefix()).isEqualTo("Async-Executor-");
                assertThat(context).doesNotHaveBean("applicationTaskExecutor");
            });
        }

        @Test
        @DisplayName("@Async는 taskExecutor와 공통 예외 처리기를 쓴다")
        void asyncConfigurerUsesTaskExecutor() {
            runner.run(context -> {
                AsyncConfigurer configurer = context.getBean(AsyncConfigurer.class);
                assertThat(configurer.getAsyncExecutor()).isSameAs(context.getBean("taskExecutor"));
                assertThat(configurer.getAsyncUncaughtExceptionHandler()).isInstanceOf(AsyncBaseExceptionHandler.class);
            });
        }

        @Test
        @DisplayName("TaskDecorator 빈이 있으면 taskExecutor 작업에 적용한다 (nova-logging의 MDC 전달)")
        void taskDecoratorApplied() {
            java.util.concurrent.atomic.AtomicBoolean decorated = new java.util.concurrent.atomic.AtomicBoolean();
            TaskDecorator decorator = runnable -> () -> {
                decorated.set(true);
                runnable.run();
            };
            runner.withBean(TaskDecorator.class, () -> decorator).run(context -> {
                ThreadPoolTaskExecutor executor = context.getBean("taskExecutor", ThreadPoolTaskExecutor.class);
                executor.submit(() -> { }).get(5, java.util.concurrent.TimeUnit.SECONDS);
                assertThat(decorated).isTrue();
            });
        }

        @Test
        @DisplayName("서비스가 taskExecutor를 직접 등록하면 그것을 쓴다")
        void customTaskExecutorWins() {
            ThreadPoolTaskExecutor custom = new ThreadPoolTaskExecutor();
            runner.withBean("taskExecutor", ThreadPoolTaskExecutor.class, () -> custom)
                    .run(context -> {
                        assertThat(context.getBean("taskExecutor")).isSameAs(custom);
                        assertThat(context.getBean(AsyncConfigurer.class).getAsyncExecutor()).isSameAs(custom);
                    });
        }
    }

    @Nested
    @DisplayName("Swagger 설정 (NovaSwaggerAutoConfiguration)")
    class Swagger {

        private final WebApplicationContextRunner runner = new WebApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(NovaSwaggerAutoConfiguration.class))
                .withPropertyValues("spring.application.name=nova-test-service");

        @Test
        @DisplayName("local 프로필 + enabled=true: 키 검사 필터와 OpenAPI 문서를 등록한다")
        void enabledOnLocal() {
            runner.withPropertyValues("spring.profiles.active=local", "nova.swagger.enabled=true", "nova.swagger.header-value=test-key")
                    .run(context -> {
                        assertThat(context).hasSingleBean(SwaggerKeyFilter.class);
                        // Authorize 창: X-Nova-Secret 은 있고, 게이트웨이 시크릿 입력 칸은 없다
                        assertThat(context.getBean(OpenAPI.class).getComponents().getSecuritySchemes())
                                .containsKey("X-Nova-Secret")
                                .doesNotContainKey("X-Gateway-Secret");
                        assertThat(context.getBean("swaggerKeyFilterRegistration", FilterRegistrationBean.class).getFilter())
                                .isSameAs(context.getBean(SwaggerKeyFilter.class));
                        assertThat(context.getBean(OpenAPI.class).getServers().get(0).getUrl()).isEqualTo("/api/test");
                    });
        }

        @Test
        @DisplayName("prod처럼 local·dev가 아니면 enabled=true여도 Swagger 빈을 만들지 않는다 (시작 실패 없음)")
        void disabledOnOtherProfiles() {
            runner.withPropertyValues("spring.profiles.active=prod", "nova.swagger.enabled=true")
                    .run(context -> {
                        assertThat(context).hasNotFailed();
                        assertThat(context).doesNotHaveBean(SwaggerKeyFilter.class);
                        assertThat(context).doesNotHaveBean(OpenAPI.class);
                    });
        }

        @Test
        @DisplayName("Swagger 를 켰는데 키(nova.swagger.header-value)가 없으면 시작 실패 (기본 키 없음)")
        void failsWithoutKey() {
            runner.withPropertyValues("spring.profiles.active=local", "nova.swagger.enabled=true")
                    .run(context -> assertThat(context).hasFailed()
                            .getFailure().rootCause().hasMessageContaining("nova.swagger.header-value"));
        }

        @Test
        @DisplayName("enabled 설정이 없으면 Swagger 빈을 만들지 않는다")
        void disabledByDefault() {
            runner.withPropertyValues("spring.profiles.active=local")
                    .run(context -> assertThat(context).doesNotHaveBean(SwaggerKeyFilter.class));
        }
    }

    @Test
    @DisplayName("imports 파일에 nova-web auto-configuration 4개가 모두 등록되어 있다")
    void registeredInImportsFile() {
        assertThat(ImportCandidates.load(AutoConfiguration.class, getClass().getClassLoader()))
                .contains(NovaWebMvcAutoConfiguration.class.getName(),
                        NovaLocaleAutoConfiguration.class.getName(),
                        NovaAsyncAutoConfiguration.class.getName(),
                        NovaSwaggerAutoConfiguration.class.getName());
    }
}
