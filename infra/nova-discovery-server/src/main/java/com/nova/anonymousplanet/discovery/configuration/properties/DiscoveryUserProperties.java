package com.nova.anonymousplanet.discovery.configuration.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.discovery.configuration.properties
 * fileName : DiscoveryUserProperties
 * author : Jinhong Min
 * date : 2026-12-23
 * description :
 * Eureka 접속 계정 (nova.discovery.user.*). 환경 변수 DISCOVERY_ADMIN_NAME·DISCOVERY_ADMIN_PASSWORD 로 넣는다.
 * 다른 서비스도 같은 값으로 접속하므로, 바꾸면 discovery 와 모든 서비스를 다시 시작한다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-23      Jinhong Min      최초 생성
 * ==============================================
 */
@ConfigurationProperties(prefix = "nova.discovery.user")
public record DiscoveryUserProperties(
        /* 아이디 */
        String name,
        /* 비밀번호. 로그에 남기지 않는다 */
        String password
) {

    public DiscoveryUserProperties {
        requireText(name, "nova.discovery.user.name", "DISCOVERY_ADMIN_NAME");
        requireText(password, "nova.discovery.user.password", "DISCOVERY_ADMIN_PASSWORD");
    }

    private static void requireText(String value, String property, String env) {
        // 환경 변수가 없으면 설정에 적힌 "${DISCOVERY_ADMIN_PASSWORD}" 글자가 그대로 들어온다. 이 값이 비밀번호가 되지 않게 막는다
        if (value == null || value.isBlank() || value.contains("${")) {
            throw new IllegalArgumentException(property + " 설정이 필요합니다. 환경 변수 " + env + " 를 넣어 주세요.");
        }
    }

    /** 비밀번호가 로그·예외 메시지에 찍히지 않게 한다 */
    @Override
    public String toString() {
        return "DiscoveryUserProperties[name=" + name + ", password=****]";
    }
}
