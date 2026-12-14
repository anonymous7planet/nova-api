package com.nova.anonymousplanet.security.configuration;

import com.nova.anonymousplanet.core.constant.LogContextCode;
import com.nova.anonymousplanet.security.configuration.properties.NovaServiceSecurityProperties;
import com.nova.anonymousplanet.security.filter.NovaSecurityFilter;
import com.nova.anonymousplanet.security.handler.NovaAccessDeniedHandler;
import com.nova.anonymousplanet.security.handler.NovaAuthenticationEntryPoint;
import com.nova.anonymousplanet.security.matcher.ManagementPortRequestMatcher;
import com.nova.anonymousplanet.security.provider.DiscoveryIpProvider;
import com.nova.anonymousplanet.security.provider.GatewayIpProvider;
import com.nova.anonymousplanet.security.provider.TrustedSourceVerifier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.test.context.junit.jupiter.web.SpringJUnitWebConfig;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import java.util.List;

import static org.mockito.Mockito.mock;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.security.configuration
 * fileName : NovaSecurityConfigurerTest
 * author : Jinhong Min
 * date : 2026-12-14
 * description :
 * 서비스 포트 직접 호출 규칙을 실제 SecurityFilterChain 으로 검증한다.
 * - 헬스체크: 누구나
 * - 로그인·관리 엔드포인트·일반 API: 허용된 출처 + 게이트웨이 시크릿
 * (허용 IP 는 테스트용 대역 10.0.0.0/24, 게이트웨이·Eureka 서비스는 없음)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-14      Jinhong Min      최초 생성
 * ==============================================
 */
@SpringJUnitWebConfig(NovaSecurityConfigurerTest.TestConfig.class)
class NovaSecurityConfigurerTest {

    private static final String SECRET = "test-secret";
    private static final String ALLOWED_IP = "10.0.0.5";
    private static final String OUTSIDE_IP = "203.0.113.9";

    @Autowired
    private WebApplicationContext context;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    private static MockHttpServletRequestBuilder call(String path, String remoteAddr, boolean withSecret) {
        MockHttpServletRequestBuilder builder = get(path).with(request -> {
            request.setRemoteAddr(remoteAddr);
            return request;
        });
        return withSecret ? builder.header(LogContextCode.GATEWAY_SECRET.getHeaderKey(), SECRET) : builder;
    }

    @Test
    @DisplayName("헬스체크는 출처·시크릿 없이도 열린다")
    void healthIsOpen() throws Exception {
        mockMvc.perform(call("/nova/management/health", OUTSIDE_IP, false))
                .andExpect(status().isOk()).andExpect(content().string("ok"));
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"/v1/login", "/nova/management/shutdown", "/v1/users/me"})
    @DisplayName("허용되지 않은 IP는 시크릿이 있어도 401 (로그인·관리 엔드포인트 포함)")
    void outsideIpIsRejected(String path) throws Exception {
        mockMvc.perform(call(path, OUTSIDE_IP, true))
                .andExpect(status().isUnauthorized());
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"/v1/login", "/nova/management/shutdown"})
    @DisplayName("허용 IP여도 시크릿이 없으면 403 (공개 경로도 시크릿 확인)")
    void allowedIpWithoutSecretIsRejected(String path) throws Exception {
        mockMvc.perform(call(path, ALLOWED_IP, false))
                .andExpect(status().isForbidden());
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"/v1/login", "/nova/management/shutdown", "/v1/users/me"})
    @DisplayName("허용 IP + 시크릿이면 통과")
    void allowedIpWithSecretPasses(String path) throws Exception {
        mockMvc.perform(call(path, ALLOWED_IP, true))
                .andExpect(status().isOk()).andExpect(content().string("ok"));
    }

    @Configuration
    @EnableWebMvc
    @EnableWebSecurity
    static class TestConfig {

        @Bean
        NovaSecurityConfigurer novaSecurityConfigurer() {
            NovaAccessDeniedHandler deniedHandler = new NovaAccessDeniedHandler();
            NovaSecurityFilter filter = new NovaSecurityFilter(
                    SECRET, deniedHandler, new NovaServiceSecurityProperties(SECRET, List.of()), new ManagementPortRequestMatcher());
            TrustedSourceVerifier verifier = new TrustedSourceVerifier(
                    mock(GatewayIpProvider.class), mock(DiscoveryIpProvider.class), List.of("10.0.0.0/24"));
            return new NovaSecurityConfigurer(filter, verifier, new NovaAuthenticationEntryPoint(), deniedHandler, new ManagementPortRequestMatcher());
        }

        @Bean
        SecurityFilterChain securityFilterChain(HttpSecurity http, NovaSecurityConfigurer configurer) throws Exception {
            return configurer.applyCommonConfig(http, new String[]{"/v1/login"}).build();
        }

        @Bean
        TestController testController() {
            return new TestController();
        }
    }

    @RestController
    static class TestController {
        @GetMapping({"/v1/login", "/nova/management/shutdown", "/nova/management/health", "/v1/users/me"})
        String ok() {
            return "ok";
        }
    }
}
