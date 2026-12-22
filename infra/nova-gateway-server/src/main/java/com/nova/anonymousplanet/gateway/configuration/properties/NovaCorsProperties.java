package com.nova.anonymousplanet.gateway.configuration.properties;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.util.List;
import java.util.regex.Pattern;

/**
 * ==============================================
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.gateway.configuration.properties
 * fileName : NovaCorsProperties
 * author : Jinhong Min
 * date : 2026-12-22
 * description :
 * 게이트웨이 CORS 설정 (설정 저장소 nova-gateway-server*.yml 의 nova.cors)
 * - allowed-origins: 다른 주소에서 이 API 를 부를 수 있는 프론트 주소 목록. 비우면 다른 주소는 모두 거부
 *   정확한 주소(http://localhost:3000)나 범위를 정한 패턴(https://*.nova.app)을 적는다
 * - allow-credentials: 브라우저가 쿠키를 함께 보내도 되는지. 지금은 토큰을 헤더·본문으로 보내므로 false
 * - 모든 사이트("*", "https://*")는 시작 실패. 쿠키를 허용하면 아무 사이트나 로그인한 사용자 대신 요청할 수 있기 때문
 * ===============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-22      Jinhong Min      최초 생성 (코드에 있던 "모든 사이트 허용"을 설정 목록으로 이동)
 * ==============================================
 */
@Slf4j
@ConfigurationProperties(prefix = "nova.cors")
public record NovaCorsProperties(
        @DefaultValue List<String> allowedOrigins,
        @DefaultValue("false") boolean allowCredentials
) {
    /** 모든 사이트를 뜻하는 값: "*", "http://*", "https://*", "https://*:8080" */
    private static final Pattern ANY_ORIGIN = Pattern.compile("^(https?://)?\\*(:[0-9*\\[\\],]+)?/?$");

    public NovaCorsProperties {
        allowedOrigins = allowedOrigins == null ? List.of() : allowedOrigins.stream()
                .filter(origin -> origin != null && !origin.isBlank())
                .map(String::trim)
                .peek(NovaCorsProperties::requireSpecific)
                .distinct()
                .toList();
        log.info("[CORS] 허용 주소: {}, 쿠키 허용: {}", allowedOrigins, allowCredentials);
    }

    private static void requireSpecific(String origin) {
        if (ANY_ORIGIN.matcher(origin).matches()) {
            throw new IllegalArgumentException("nova.cors.allowed-origins 에 모든 사이트('" + origin
                    + "')는 적을 수 없습니다. 프론트 주소를 적어 주세요. (예: http://localhost:3000, https://*.nova.app)");
        }
    }
}
