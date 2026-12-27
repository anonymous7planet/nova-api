package com.nova.anonymousplanet.member.configuration.security;



import com.nova.anonymousplanet.security.configuration.NovaSecurityConfigurer;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.SecurityFilterChain;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.configuration.security
 * fileName : SecurityConfiguration
 * author : Jinhong Min
 * date : 2026-12-27
 * description : 보안 설정 (출처 검사는 nova-security 의 공통 설정)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-27      Jinhong Min      최초 생성
 * ==============================================
 */
@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class SecurityConfiguration {

    private final NovaSecurityConfigurer novaConfigurer;

    // 로그인 없이 쓰는 주소는 게이트웨이 설정(nova.security.free-paths)에서만 정한다.
    // 서비스에서는 모든 주소가 같은 출처 검사(게이트웨이·허용 IP)를 받으므로 여기에는 적지 않는다.
    private static final String[] SERVICE_FREE_PATHS = {};

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        // 1. 라이브러리가 제공하는 공통 설정(CSRF, Session, Filter) 적용
        return novaConfigurer.applyCommonConfig(http, SERVICE_FREE_PATHS).build();
    }

}
