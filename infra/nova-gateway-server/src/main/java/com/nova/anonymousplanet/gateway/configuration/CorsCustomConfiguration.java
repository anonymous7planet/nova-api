package com.nova.anonymousplanet.gateway.configuration;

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
 * - allowedOrigins: 허용 Origin 리스트
 * - allowedHeaders: 허용 헤더 리스트
 * - allowedMethods: 허용 HTTP 메서드
 * - allowCredentials: 쿠키 인증 허용 여부
 * - maxAge: preflight 결과 캐시 시간(초)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2025-11-09      Jinhong Min      최초 생성
 * 2026-12-22      Jinhong Min      허용 메서드에 PATCH 추가
 * ==============================================
 */
@Configuration
public class CorsCustomConfiguration {

    @Bean
    public CorsConfigurationSource corsCustomConfig() {
        CorsConfiguration config = new CorsConfiguration();

        // ✅ 허용할 Origin
//        config.setAllowedOrigins(Arrays.asList(
//            "http://localhost:3000",
//            "https://nova.app"
//        ));

        config.setAllowedOriginPatterns(List.of("*"));

        // ✅ 허용 메서드 (OPTIONS는 브라우저의 사전 확인 요청)
        config.setAllowedMethods(Arrays.asList("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));

        // ✅ 허용 헤더
        config.setAllowedHeaders(List.of("*"));
//        config.setAllowedHeaders(Arrays.asList("Authorization", "Content-Type", "X-Requested-With"));

        // ✅ 브라우저 스크립트가 읽을 수 있는 응답 헤더 (429 응답의 재시도 대기 시간)
        config.setExposedHeaders(List.of("Retry-After"));

        // ✅ 쿠키 허용
        config.setAllowCredentials(true);

        // ✅ Preflight 캐시 유지 시간 (초)
        config.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }
}
