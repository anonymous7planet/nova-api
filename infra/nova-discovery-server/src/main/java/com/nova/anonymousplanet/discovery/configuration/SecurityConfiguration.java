package com.nova.anonymousplanet.discovery.configuration;


import com.nova.anonymousplanet.discovery.configuration.properties.DiscoveryUserProperties;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.discovery.configuration
 * fileName : SecurityConfiguration
 * author : Jinhong Min
 * date : 2025-04-07
 * description :
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2025-04-07      Jinhong Min      최초 생성
 * 2026-12-23      Jinhong Min      고정 계정 제거: 계정을 설정에서 읽음, 헬스체크는 로그인 없이 허용
 * ==============================================
 */
@Configuration
@EnableConfigurationProperties(DiscoveryUserProperties.class)
public class SecurityConfiguration {


    @Bean
    public BCryptPasswordEncoder bCryptPasswordEncoder() {
        return new BCryptPasswordEncoder();
    }


    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http,
                                           @Value("${management.endpoints.web.base-path:/actuator}") String managementBasePath) throws Exception {

        // csrf disabled
        http.csrf(AbstractHttpConfigurer::disable);

        // 헬스체크(Docker 등)만 로그인 없이 허용하고, Eureka 화면·서비스 등록·나머지 관리 경로는 모두 로그인이 필요하다
        http.authorizeHttpRequests((auth) -> auth
                .requestMatchers(HttpMethod.GET, managementBasePath + "/health").permitAll()
                .anyRequest().authenticated());

        // 로그인 방식은 http 베이직 방식
        http.httpBasic(Customizer.withDefaults());
        return http.build();
    }

    // 서버에 접속할 수 있는 계정(인메모리). 값은 설정(nova.discovery.user)에서만 읽는다
    @Bean
    public UserDetailsService userDetailsService(DiscoveryUserProperties properties) {

        // 사용자 생성
        UserDetails admin = User.builder()
                .username(properties.name())
                .password(bCryptPasswordEncoder().encode(properties.password()))
                .roles("ADMIN")
                .build();
        return new InMemoryUserDetailsManager(admin);
    }
}
