package com.nova.anonymousplanet.security.configuration;

import tools.jackson.databind.json.JsonMapper;
import com.nova.anonymousplanet.core.configuration.NovaJacksonAutoConfiguration;
import com.nova.anonymousplanet.security.filter.NovaSecurityFilter;
import com.nova.anonymousplanet.security.handler.NovaAccessDeniedHandler;
import com.nova.anonymousplanet.security.handler.NovaAuthenticationEntryPoint;
import com.nova.anonymousplanet.security.provider.DiscoveryIpProvider;
import com.nova.anonymousplanet.security.provider.GatewayIpProvider;
import com.nova.anonymousplanet.security.provider.TrustedSourceVerifier;
import org.springframework.mock.web.MockHttpServletRequest;
import feign.RequestInterceptor;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.boot.context.annotation.ImportCandidates;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.cloud.client.discovery.DiscoveryClient;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.converter.StringHttpMessageConverter;
import org.springframework.http.converter.json.JacksonJsonHttpMessageConverter;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.security.configuration
 * fileName : NovaSecurityAutoConfigurationTest
 * author : Jinhong Min
 * date : 2026-12-10
 * description :
 * nova-security auto-configuration(보안 필터·IP 확인·Feign 헤더 전파·XSS 응답)이
 * 서블릿 앱에서만 켜지고, 서비스가 직접 등록한 빈은 덮어쓰지 않는지 검증
 * (Eureka 대신 DiscoveryClient는 Mock으로 대신한다)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-10      Jinhong Min      최초 생성
 * ==============================================
 */
class NovaSecurityAutoConfigurationTest {

    private final DiscoveryClient discoveryClient = mock(DiscoveryClient.class);

    private final WebApplicationContextRunner runner = new WebApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(NovaSecurityAutoConfiguration.class))
            .withBean(DiscoveryClient.class, () -> discoveryClient)
            .withPropertyValues(
                    "spring.application.name=nova-test-service",
                    "nova.security.x-gateway-secret=test-only-secret");

    @Test
    @DisplayName("서블릿 앱: 보안 필터·IP 확인·공통 설정·예외 처리기·Feign 인터셉터를 등록한다")
    void servletApplication() {
        runner.run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).hasSingleBean(NovaSecurityFilter.class);
            assertThat(context).hasSingleBean(GatewayIpProvider.class);
            assertThat(context).hasSingleBean(DiscoveryIpProvider.class);
            assertThat(context).hasSingleBean(TrustedSourceVerifier.class);
            assertThat(context).hasSingleBean(NovaSecurityConfigurer.class);
            assertThat(context).hasSingleBean(NovaAuthenticationEntryPoint.class);
            assertThat(context).hasSingleBean(NovaAccessDeniedHandler.class);
            assertThat(context).hasSingleBean(RequestInterceptor.class);
        });
    }

    @Test
    @DisplayName("게이트웨이 시크릿 설정이 없으면 시작 단계에서 실패한다 (기본값으로 동작하지 않음)")
    void failsWithoutGatewaySecret() {
        new WebApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(NovaSecurityAutoConfiguration.class))
                .withBean(DiscoveryClient.class, () -> discoveryClient)
                .withPropertyValues("spring.application.name=nova-test-service")
                .run(context -> assertThat(context).hasFailed()
                        .getFailure().rootCause().hasMessageContaining("nova.security.x-gateway-secret"));
    }

    @Test
    @DisplayName("게이트웨이 시크릿의 환경 변수가 없으면(${...} 그대로) 시작에 실패한다")
    void failsWhenGatewaySecretVariableIsMissing() {
        runner.withPropertyValues("nova.security.x-gateway-secret=${NOT_SET_SECRET}")
                .run(context -> assertThat(context).hasFailed());
    }

    @Test
    @DisplayName("nova.security.allowed-ips 설정을 읽어 직접 호출 허용 IP로 쓴다")
    void allowedIpsFromProperties() {
        runner.withPropertyValues("nova.security.allowed-ips=127.0.0.1,192.168.0.0/16")
                .run(context -> {
                    TrustedSourceVerifier verifier = context.getBean(TrustedSourceVerifier.class);
                    MockHttpServletRequest request = new MockHttpServletRequest();
                    request.setRemoteAddr("192.168.3.4");
                    assertThat(verifier.isTrusted(request)).isTrue();
                    request.setRemoteAddr("8.8.8.8");
                    assertThat(verifier.isTrusted(request)).isFalse();
                });
    }

    @Test
    @DisplayName("허용 IP 표기가 잘못되면 시작 단계에서 실패한다")
    void failsWithInvalidAllowedIp() {
        runner.withPropertyValues("nova.security.allowed-ips=10.0.0.0/99")
                .run(context -> assertThat(context).hasFailed());
    }

    @Test
    @DisplayName("스케줄링이 켜져 시작하자마자 Eureka에서 게이트웨이 IP 목록을 가져온다")
    void gatewayIpsRefreshedOnStartup() {
        runner.run(context -> verify(discoveryClient, timeout(3000).atLeastOnce()).getInstances("nova-gateway-server"));
    }

    @Test
    @DisplayName("서비스가 GatewayIpProvider를 직접 등록하면 그것을 쓴다")
    void customGatewayIpProviderWins() {
        GatewayIpProvider custom = new GatewayIpProvider(discoveryClient);
        runner.withBean("customGatewayIpProvider", GatewayIpProvider.class, () -> custom)
                .run(context -> assertThat(context.getBean(GatewayIpProvider.class)).isSameAs(custom));
    }

    @Test
    @DisplayName("웹 앱이 아니면 등록하지 않는다")
    void notWebApplication() {
        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(NovaSecurityAutoConfiguration.class))
                .withBean(DiscoveryClient.class, () -> discoveryClient)
                .run(context -> {
                    assertThat(context).doesNotHaveBean(NovaSecurityFilter.class);
                    assertThat(context).doesNotHaveBean(GatewayIpProvider.class);
                });
    }

    @Test
    @DisplayName("XSS: 서블릿 앱의 JSON 응답 컨버터가 xssObjectMapper를 쓰도록 바꾼다")
    void xssWebMvcReplacesJacksonConverter() {
        new WebApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(
                        XssWebMvcAutoConfiguration.class,
                        XssAutoConfiguration.class,
                        NovaJacksonAutoConfiguration.class,
                        JacksonAutoConfiguration.class))
                .run(context -> {
                    assertThat(context).hasBean("xssServerHttpMessageConvertersCustomizer");
                    JsonMapper xss = context.getBean("xssObjectMapper", JsonMapper.class);
                    List<HttpMessageConverter<?>> converters = new ArrayList<>(List.of(
                            new StringHttpMessageConverter(), new JacksonJsonHttpMessageConverter(JsonMapper.builder().build())));

                    XssWebMvcAutoConfiguration.replaceJsonConverter(converters, xss, context.getBean("rawObjectMapper", JsonMapper.class));

                    assertThat(converters.get(0)).isInstanceOf(StringHttpMessageConverter.class);
                    assertThat(((JacksonJsonHttpMessageConverter) converters.get(1)).getMapper()).isSameAs(xss);
                });
    }

    @Test
    @DisplayName("XSS: 웹 앱이 아니면 MVC 설정을 등록하지 않는다")
    void xssWebMvcNotWebApplication() {
        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(
                        XssWebMvcAutoConfiguration.class,
                        XssAutoConfiguration.class,
                        JacksonAutoConfiguration.class))
                .run(context -> assertThat(context).doesNotHaveBean(XssWebMvcAutoConfiguration.class));
    }

    @Test
    @DisplayName("imports 파일에 nova-security auto-configuration 3개가 모두 등록되어 있다")
    void registeredInImportsFile() {
        assertThat(ImportCandidates.load(AutoConfiguration.class, getClass().getClassLoader()))
                .contains(XssAutoConfiguration.class.getName(),
                        XssWebMvcAutoConfiguration.class.getName(),
                        NovaSecurityAutoConfiguration.class.getName());
    }
}
