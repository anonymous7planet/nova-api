package com.nova.anonymousplanet.security.configuration;

import com.nova.anonymousplanet.core.constant.SecurityConstants;
import com.nova.anonymousplanet.security.filter.NovaSecurityFilter;
import com.nova.anonymousplanet.security.handler.NovaAccessDeniedHandler;
import com.nova.anonymousplanet.security.handler.NovaAuthenticationEntryPoint;
import com.nova.anonymousplanet.security.matcher.ManagementPortRequestMatcher;
import com.nova.anonymousplanet.security.provider.TrustedSourceVerifier;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.security.configuration
 * fileName : NovaSecurityConfigurer
 * author : Jinhong Min
 * date : 2026-02-02
 * description :
 * 하위 서비스 공통 SecurityFilterChain 설정.
 * - 헬스체크·Swagger·정적 파일(SecurityConstants.SERVICE_IGNORED_PATH_PATTERNS) : 누구나 허용
 * - 그 외 모든 경로(로그인·공개 API·관리 엔드포인트 포함)                       : 믿을 수 있는 출처(TrustedSourceVerifier)만 허용
 *   + NovaSecurityFilter 가 X-Gateway-Secret 을 확인한다.
 *   로그인이 필요한지는 게이트웨이가 판단하므로, 서비스에서 "공개 경로"는 출처 검사까지 면제하지 않는다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-02-02      Jinhong Min      최초 생성
 * 2026-12-14      Jinhong Min      공개 경로도 출처 검사, 동작하지 않던 web.ignoring 빈 제거, 허용 IP 설정 반영
 * 2026-12-14      Jinhong Min      관리 전용 포트로 온 요청은 허용 (Prometheus 수집, 외부에 열지 않는 내부 포트)
 * ==============================================
 */
@RequiredArgsConstructor
public class NovaSecurityConfigurer {
    private final NovaSecurityFilter novaSecurityFilter;
    private final TrustedSourceVerifier trustedSourceVerifier;
    private final NovaAuthenticationEntryPoint novaAuthenticationEntryPoint;
    private final NovaAccessDeniedHandler novaAccessDeniedHandler;
    private final ManagementPortRequestMatcher managementPortRequestMatcher;

    /**
     * @param serviceFreePaths 서비스의 로그인 면제 경로 (보통 비워 둔다). 로그인 면제는 게이트웨이 설정(nova.security.free-paths)에서 정하고, 서비스에서는 다른 경로와 같이 출처 검사를 받는다.
     */
    public HttpSecurity applyCommonConfig(HttpSecurity http, String[] serviceFreePaths) throws Exception {
        AuthorizationManager<RequestAuthorizationContext> trustedSource = trustedSourceAuthorization();
        return http
                .csrf(AbstractHttpConfigurer::disable)
                .exceptionHandling(conf -> conf
                        .authenticationEntryPoint(novaAuthenticationEntryPoint)
                        .accessDeniedHandler(novaAccessDeniedHandler)
                )
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .sessionManagement(session ->
                        session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .addFilterBefore(novaSecurityFilter, UsernamePasswordAuthenticationFilter.class)
                .authorizeHttpRequests(auth -> {
                    // 0. 관리 전용 포트(내부망 전용)로 온 요청: Prometheus 수집·헬스체크. 외부에 열지 않는 것이 전제다
                    auth.requestMatchers(managementPortRequestMatcher).permitAll();
                    // 1. 헬스체크·Swagger·정적 파일: 검사 없이 허용 (Swagger 는 SwaggerKeyFilter 가 따로 확인)
                    auth.requestMatchers(SecurityConstants.SERVICE_IGNORED_PATH_PATTERNS.toArray(String[]::new)).permitAll();
                    // 2. 로그인 면제 경로: 로그인은 필요 없지만 출처는 확인한다
                    if (serviceFreePaths != null && serviceFreePaths.length > 0) {
                        auth.requestMatchers(serviceFreePaths).access(trustedSource);
                    }
                    // 3. 나머지 전부: 게이트웨이·등록된 서비스·허용 IP 에서 온 요청만
                    auth.anyRequest().access(trustedSource);
                });
    }

    AuthorizationManager<RequestAuthorizationContext> trustedSourceAuthorization() {
        return (authentication, context) ->
                new AuthorizationDecision(trustedSourceVerifier.isTrusted(context.getRequest()));
    }
}
