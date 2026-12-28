package com.nova.anonymousplanet.security.configuration;

import com.nova.anonymousplanet.core.util.SecretUtils;
import com.nova.anonymousplanet.security.configuration.properties.NovaServiceSecurityProperties;
import com.nova.anonymousplanet.security.feign.NovaFeignInterceptor;
import com.nova.anonymousplanet.security.filter.NovaSecurityFilter;
import com.nova.anonymousplanet.security.handler.NovaAccessDeniedHandler;
import com.nova.anonymousplanet.security.handler.NovaAuthenticationEntryPoint;
import com.nova.anonymousplanet.security.matcher.ManagementPortRequestMatcher;
import com.nova.anonymousplanet.security.provider.DiscoveryIpProvider;
import com.nova.anonymousplanet.security.provider.GatewayIpProvider;
import com.nova.anonymousplanet.security.provider.TrustedSourceVerifier;
import com.nova.anonymousplanet.security.resolver.NovaUserArgumentResolver;
import feign.RequestInterceptor;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.cloud.client.discovery.DiscoveryClient;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import com.nova.anonymousplanet.security.interceptor.InternalApiInterceptor;
import com.nova.anonymousplanet.security.interceptor.NovaAdminAccessInterceptor;

import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.security.configuration
 * fileName : NovaSecurityAutoConfiguration
 * author : Jinhong Min
 * date : 2026-02-02
 * description :
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-02-02      Jinhong Min      최초 생성
 * 2026-12-09      Jinhong Min      관리자 API(/v1/admin/**) 권한 검사 인터셉터 등록
 * 2026-12-10      Jinhong Min      auto-configuration으로 전환(imports 등록, 서블릿 앱 전용), Gateway/DiscoveryIpProvider를 빈으로 등록
 * 2026-12-12      Jinhong Min      게이트웨이 시크릿이 비어 있으면 시작 실패
 * 2026-12-14      Jinhong Min      TrustedSourceVerifier 빈 추가(허용 IP 설정 반영)
 * 2026-12-14      Jinhong Min      관리 전용 포트 매처(ManagementPortRequestMatcher) 빈 추가
 * ==============================================
 */
@AutoConfiguration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@EnableScheduling // GatewayIpProvider의 게이트웨이 IP 주기 갱신(@Scheduled)에 필요
@EnableConfigurationProperties(NovaServiceSecurityProperties.class) // 중요: 프로퍼티 활성화
@RequiredArgsConstructor
public class NovaSecurityAutoConfiguration implements WebMvcConfigurer {

    @Value("${nova.security.x-gateway-secret:}")
    private String gatewaySecret;

    @Value("${spring.application.name}")
    private String serviceName;

    private final NovaServiceSecurityProperties novaServiceSecurityProperties;

    /**
     * 1. 보안 설정 팩토리 빈 등록
     * 서비스의 SecurityFilterChain에서 공통 설정을 쉽게 불러올 수 있게 합니다.
     */
    // 1. 401 인증 예외 핸들러 빈 등록
    @Bean
    @ConditionalOnMissingBean
    public NovaAuthenticationEntryPoint novaAuthenticationEntryPoint() {
        return new NovaAuthenticationEntryPoint();
    }

    // 2. 403 인가 예외 핸들러 빈 등록
    @Bean
    @ConditionalOnMissingBean
    public NovaAccessDeniedHandler novaAccessDeniedHandler() {
        return new NovaAccessDeniedHandler();
    }

    /**
     * Eureka에 등록된 게이트웨이 인스턴스 IP 목록 (30초마다 갱신)
     */
    @Bean
    @ConditionalOnMissingBean
    public GatewayIpProvider gatewayIpProvider(DiscoveryClient discoveryClient) {
        return new GatewayIpProvider(discoveryClient);
    }

    /**
     * Eureka에 등록된 서비스 인스턴스인지 확인 (서비스 간 직접 호출 허용 판단)
     */
    @Bean
    @ConditionalOnMissingBean
    public DiscoveryIpProvider discoveryIpProvider(DiscoveryClient discoveryClient) {
        return new DiscoveryIpProvider(discoveryClient);
    }

    /**
     * 요청 출처 확인: 게이트웨이 IP · Eureka 등록 서비스 · 설정의 허용 IP(nova.security.allowed-ips)
     */
    @Bean
    @ConditionalOnMissingBean
    public TrustedSourceVerifier trustedSourceVerifier(GatewayIpProvider gatewayIpProvider,
                                                       DiscoveryIpProvider discoveryIpProvider) {
        return new TrustedSourceVerifier(gatewayIpProvider, discoveryIpProvider,
                novaServiceSecurityProperties.allowedIps());
    }

    /**
     * 관리 전용 포트(management.server.port)로 온 요청인지 확인 (Prometheus 수집·헬스체크용 내부 포트)
     */
    @Bean
    @ConditionalOnMissingBean
    public ManagementPortRequestMatcher managementPortRequestMatcher() {
        return new ManagementPortRequestMatcher();
    }

    @Bean
    @ConditionalOnMissingBean
    public NovaSecurityConfigurer novaSecurityConfigurer(
            NovaSecurityFilter filter,
            TrustedSourceVerifier trustedSourceVerifier,
            NovaAuthenticationEntryPoint authenticationEntryPoint,
            NovaAccessDeniedHandler accessDeniedHandler,
            ManagementPortRequestMatcher managementPortRequestMatcher) {
        return new NovaSecurityConfigurer(
                filter,
                trustedSourceVerifier,
                authenticationEntryPoint,
                accessDeniedHandler,
                managementPortRequestMatcher
        );
    }

    /**
     * 2. 컨트롤러 파라미터 리졸버 등록
     * @CurrentUserId, @CurrentUserUserInfo 어노테이션을 처리합니다.
     */
    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(new NovaUserArgumentResolver());
    }

    /**
     * 관리자 API 권한 검사 인터셉터 등록
     * /v1/admin/** 경로는 매니저 이상(SYSTEM·ADMIN·MANAGER)만 호출할 수 있다.
     * /internal/** 경로는 다른 서비스만 호출할 수 있다.
     */
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new NovaAdminAccessInterceptor())
                .addPathPatterns(NovaAdminAccessInterceptor.ADMIN_PATH_PATTERN);
        registry.addInterceptor(new InternalApiInterceptor())
                .addPathPatterns(InternalApiInterceptor.INTERNAL_PATH_PATTERN);
    }

    /**
     * 3. 보안 필터 빈 등록
     * Gateway Secret 검증 및 UserContext(ThreadLocal) 적재를 담당합니다.
     */
    @Bean
    @ConditionalOnMissingBean
    public NovaSecurityFilter novaSecurityFilter(NovaAccessDeniedHandler novaAccessDeniedHandler,
                                                 ManagementPortRequestMatcher managementPortRequestMatcher) {
        // 게이트웨이 시크릿이 없으면 모든 요청이 막히거나(불일치) 빈 값끼리 통과할 수 있으므로 시작 단계에서 막는다
        String secret = SecretUtils.require(gatewaySecret, "nova.security.x-gateway-secret");
        return new NovaSecurityFilter(secret, novaAccessDeniedHandler, novaServiceSecurityProperties, managementPortRequestMatcher);
    }

    /**
     * 4. 서비스 간 통신(Feign) 인터셉터 등록
     * OpenFeign이 프로젝트에 포함되어 있을 때만 동작하며, 보안 헤더를 자동으로 전파합니다.
     */
    @Bean
    @ConditionalOnClass(name = "feign.RequestInterceptor")
    @ConditionalOnMissingBean
    public RequestInterceptor novaFeignInterceptor() {
        return new NovaFeignInterceptor(gatewaySecret, serviceName);
    }
}