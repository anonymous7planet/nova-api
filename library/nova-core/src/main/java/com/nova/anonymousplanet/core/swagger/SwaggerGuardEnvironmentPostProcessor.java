package com.nova.anonymousplanet.core.swagger;

import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

import java.util.Arrays;
import java.util.Map;
import java.util.Set;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.core.swagger
 * fileName : SwaggerGuardEnvironmentPostProcessor
 * author : Jinhong Min
 * date : 2026-12-14
 * description :
 * Swagger(API 문서)를 켜도 되는 환경인지 앱 시작 때 한 번 판단하고, 아니면 강제로 끈다. 게이트웨이·서비스 공통.
 * - 켜지는 조건 (셋 다 만족해야 함)
 *   1. nova.swagger.enabled=true
 *   2. 활성 프로필에 local 또는 dev 가 있음
 *   3. 활성 프로필에 prod·staging 이 없음 (예: prod,dev 를 함께 켜도 끈다)
 * - 끌 때는 가장 우선하는 설정으로 아래 값을 덮어쓴다. 설정 파일에 무엇을 적어도 바뀌지 않는다.
 *   springdoc.api-docs.enabled=false, springdoc.swagger-ui.enabled=false, nova.swagger.enabled=false
 * - springdoc 은 기본값이 "켜짐"이라, 이 처리가 없으면 설정을 빠뜨린 환경에서 API 문서가 열린다.
 * - 설정 서버(config-server) 값까지 읽은 뒤에 판단하도록 가장 늦게 실행한다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-14      Jinhong Min      최초 생성
 * ==============================================
 */
public class SwaggerGuardEnvironmentPostProcessor implements EnvironmentPostProcessor, Ordered {

    static final String PROPERTY_SOURCE_NAME = "novaSwaggerGuard";
    static final Set<String> ALLOWED_PROFILES = Set.of("local", "dev");
    static final Set<String> BLOCKED_PROFILES = Set.of("prod", "staging");

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        if (isSwaggerAllowed(environment)) {
            return;
        }
        environment.getPropertySources().addFirst(new MapPropertySource(PROPERTY_SOURCE_NAME, Map.of(
                "springdoc.api-docs.enabled", "false",
                "springdoc.swagger-ui.enabled", "false",
                "nova.swagger.enabled", "false")));
    }

    /** Swagger 를 켜도 되는 환경인지 */
    public static boolean isSwaggerAllowed(ConfigurableEnvironment environment) {
        boolean enabled = environment.getProperty("nova.swagger.enabled", Boolean.class, false);
        Set<String> profiles = Set.copyOf(Arrays.asList(environment.getActiveProfiles()));
        boolean allowedProfile = profiles.stream().anyMatch(ALLOWED_PROFILES::contains);
        boolean blockedProfile = profiles.stream().anyMatch(BLOCKED_PROFILES::contains);
        return enabled && allowedProfile && !blockedProfile;
    }

    @Override
    public int getOrder() {
        return Ordered.LOWEST_PRECEDENCE;
    }
}
