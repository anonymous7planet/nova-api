package com.nova.anonymousplanet.gateway.configuration;

import com.nova.anonymousplanet.gateway.configuration.properties.NovaCorsProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.reactive.CorsConfigurationSource;
import org.springframework.web.cors.reactive.UrlBasedCorsConfigurationSource;

import java.util.Arrays;
import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.gateway.configuration
 * fileName : CorsCustomConfiguration
 * author : Jinhong Min
 * date : 2025-11-09
 * description :
 * 주요 옵션 정리:
 * - allowedOrigins: 허용 Origin 리스트 (설정 nova.cors.allowed-origins, NovaCorsProperties)
 * - allowedHeaders: 허용 헤더 리스트
 * - allowedMethods: 허용 HTTP 메서드
 * - allowCredentials: 쿠키 인증 허용 여부 (설정 nova.cors.allow-credentials)
 * - maxAge: preflight 결과 캐시 시간(초)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2025-11-09      Jinhong Min      최초 생성
 * 2026-12-22      Jinhong Min      허용 메서드에 PATCH 추가
 * 2026-12-22      Jinhong Min      허용 주소·쿠키 허용을 설정(nova.cors)으로 이동 (모든 사이트 허용 삭제)
 * ==============================================
 */
@Configuration
@EnableConfigurationProperties(NovaCorsProperties.class)
public class CorsCustomConfiguration {

    @Bean
    public CorsConfigurationSource corsCustomConfig(NovaCorsProperties properties) {
        CorsConfiguration config = new CorsConfiguration();

        // ✅ 허용할 Origin (설정 목록. 정확한 주소와 https://*.nova.app 같은 패턴 모두 가능, 비우면 다른 주소는 모두 거부)
        config.setAllowedOriginPatterns(properties.allowedOrigins());

        // ✅ 허용 메서드 (OPTIONS는 브라우저의 사전 확인 요청)
        config.setAllowedMethods(Arrays.asList("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));

        // ✅ 허용 헤더
        config.setAllowedHeaders(List.of("*"));
//        config.setAllowedHeaders(Arrays.asList("Authorization", "Content-Type", "X-Requested-With"));

        // ✅ 브라우저 스크립트가 읽을 수 있는 응답 헤더 (429 응답의 재시도 대기 시간)
        config.setExposedHeaders(List.of("Retry-After"));

        // ✅ 쿠키 허용 (설정. 지금은 토큰을 헤더·본문으로 보내므로 false)
        config.setAllowCredentials(properties.allowCredentials());

        // ✅ Preflight 캐시 유지 시간 (초)
        config.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        // 채팅 신호 연결은 검사하지 않는다. 앱도 Origin 을 붙이는데, HTTPS 를 로드밸런서가 풀면 게이트웨이 주소와 달라 보여 막힌다.
        // 브라우저는 웹소켓에 토큰 헤더를 붙일 수 없으므로 다른 사이트가 이 주소로 연결해도 로그인 확인에서 막힌다
        return exchange -> GatewayRouteConfiguration.CHAT_SOCKET_PATH.equals(exchange.getRequest().getPath().value())
                ? null : source.getCorsConfiguration(exchange);
    }
}
