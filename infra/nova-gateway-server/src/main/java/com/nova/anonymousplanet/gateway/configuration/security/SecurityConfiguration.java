package com.nova.anonymousplanet.gateway.configuration.security;

import com.nova.anonymousplanet.core.constant.SecurityConstants;
import com.nova.anonymousplanet.gateway.configuration.properties.NovaGatewaySecurityProperties;
import com.nova.anonymousplanet.gateway.constant.GatewayErrorCode;
import com.nova.anonymousplanet.gateway.util.NovaGatewayResponseUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.security.oauth2.server.resource.web.server.authentication.ServerBearerTokenAuthenticationConverter;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.web.server.authentication.ServerAuthenticationConverter;
import org.springframework.security.web.server.util.matcher.AndServerWebExchangeMatcher;
import org.springframework.security.web.server.util.matcher.NegatedServerWebExchangeMatcher;
import org.springframework.security.web.server.util.matcher.OrServerWebExchangeMatcher;
import org.springframework.security.web.server.util.matcher.ServerWebExchangeMatcher;
import org.springframework.security.web.server.util.matcher.ServerWebExchangeMatchers;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.gateway.configuration.security
 * fileName : SecurityConfiguration
 * author : Jinhong Min
 * date : 2026-03-10
 * description :
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-03-10      Jinhong Min      최초 생성
 * 2026-12-14      Jinhong Min      관리 경로(/nova/management/**)를 ADMIN 전용으로 제한, 권한 부족 시 403 응답
 * 2026-12-14      Jinhong Min      관리 전용 포트로 온 요청은 허용 (Prometheus 수집, 외부에 열지 않는 내부 포트)
 * 2026-12-15      Jinhong Min      토큰 검증을 Spring Security oauth2ResourceServer 로 변경, 토큰 오류도 공통 형식으로 응답
 * ==============================================
 */
@Slf4j
@Configuration
@EnableWebFluxSecurity
@RequiredArgsConstructor
public class SecurityConfiguration {
    private final ReactiveJwtDecoder reactiveJwtDecoder;
    private final JwtSessionAuthenticationConverter jwtSessionAuthenticationConverter;
    private final GatewayAuthenticationEntryPoint gatewayAuthenticationEntryPoint;

    private final NovaGatewaySecurityProperties novaGatewaySecurityProperties;
    private final ManagementPortExchangeMatcher managementPortExchangeMatcher;

    @Bean
    public SecurityWebFilterChain securityWebFilterChain(ServerHttpSecurity http) {
        return http
                // 1. CSRF, Form Login, HTTP Basic 등 불필요한 설정 비활성화 (Stateless)
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .formLogin(ServerHttpSecurity.FormLoginSpec::disable)
                .httpBasic(ServerHttpSecurity.HttpBasicSpec::disable)

                // 2. 예외 처리 종착역 설정
                .exceptionHandling(exception -> exception
                        .authenticationEntryPoint(gatewayAuthenticationEntryPoint)
                        // 로그인은 했지만 권한이 부족할 때(예: 일반 회원이 관리 경로 호출) → 403
                        .accessDeniedHandler((exchange, denied) ->
                                NovaGatewayResponseUtils.sendError(exchange, GatewayErrorCode.INSUFFICIENT_ROLE))
                )

                // 3. 경로별 권한 설정
                // 순서가 중요하다: 먼저 맞는 규칙이 적용된다
                .authorizeExchange(exchange -> exchange
                        // 관리 전용 포트(내부망 전용)로 온 요청: Prometheus 수집·헬스체크. 외부에 열지 않는 것이 전제다
                        .matchers(managementPortExchangeMatcher).permitAll()
                        .pathMatchers(SecurityConstants.MONITORING_PATHS.toArray(String[]::new)).permitAll() // 헬스체크
                        // 관리 경로(busrefresh·metrics 등)는 최고관리자(SYSTEM)만. YAML 공개 경로(free-paths)에 넣어도 열리지 않도록 화이트리스트보다 먼저 둔다
                        .pathMatchers(SecurityConstants.MANAGEMENT_PATH_PATTERN).hasRole("SYSTEM")
                        .pathMatchers(novaGatewaySecurityProperties.getFinalFreePaths().toArray(String[]::new)).permitAll() // 로그인 없이 통과 (인프라 경로 + 설정 nova.security.free-paths)
                        .anyExchange().authenticated()        // 그 외 모든 요청은 인증 필요
                )

                // 4. 토큰 검증 (가장 핵심): 토큰 꺼내기 → 서명·만료 확인 → Redis 세션 확인
                .oauth2ResourceServer(oauth2 -> oauth2
                        .bearerTokenConverter(bearerTokenConverter())
                        .authenticationEntryPoint(gatewayAuthenticationEntryPoint) // 토큰 오류도 공통 형식으로 응답
                        .jwt(jwt -> jwt
                                .jwtDecoder(reactiveJwtDecoder)
                                .jwtAuthenticationConverter(jwtSessionAuthenticationConverter))
                )
                .build();
    }

    /**
     * 요청에서 토큰을 꺼내는 규칙
     * 토큰을 확인하지 않아도 되는 요청은 토큰이 있어도 꺼내지 않는다.
     * (만료된 토큰이 헤더에 남아 있어도 로그인·토큰 재발급은 할 수 있어야 한다)
     */
    private ServerAuthenticationConverter bearerTokenConverter() {
        ServerWebExchangeMatcher freePathsMatcher = ServerWebExchangeMatchers.pathMatchers(
                novaGatewaySecurityProperties.getFinalFreePaths().toArray(String[]::new)
        );
        // 관리 경로는 공개 경로에 들어 있어도(YAML free-paths) 항상 토큰을 확인한다 → 권한 판단에 필요
        ServerWebExchangeMatcher managementMatcher = ServerWebExchangeMatchers.pathMatchers(SecurityConstants.MANAGEMENT_PATH_PATTERN);
        // 관리 전용 포트로 온 요청은 토큰을 보지 않는다
        ServerWebExchangeMatcher tokenRequiredMatcher = new AndServerWebExchangeMatcher(
                new NegatedServerWebExchangeMatcher(managementPortExchangeMatcher),
                new OrServerWebExchangeMatcher(managementMatcher, new NegatedServerWebExchangeMatcher(freePathsMatcher)));

        ServerBearerTokenAuthenticationConverter bearerTokenConverter = new ServerBearerTokenAuthenticationConverter();
        return exchange -> tokenRequiredMatcher.matches(exchange)
                .filter(ServerWebExchangeMatcher.MatchResult::isMatch)
                .flatMap(match -> bearerTokenConverter.convert(exchange));
    }
}
