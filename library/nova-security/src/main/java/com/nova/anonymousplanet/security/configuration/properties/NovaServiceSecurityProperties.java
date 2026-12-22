package com.nova.anonymousplanet.security.configuration.properties;

import com.nova.anonymousplanet.core.constant.SecurityConstants;
import com.nova.anonymousplanet.core.util.PathUtils;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.security.configuration.properties
 * fileName : NovaServiceSecurityProperties
 * author : Jinhong Min
 * date : 2026-02-02
 * description :
 * 서비스 보안 설정 (nova.security.*)
 * - x-gateway-secret : 게이트웨이·서비스끼리만 아는 내부 시크릿
 * - allowed-ips      : 게이트웨이를 거치지 않고 서비스 포트로 직접 호출해도 되는 IP·CIDR 목록.
 *                      local·dev 에서만 적는다. 비어 있으면(기본값) 게이트웨이와 Eureka 에 등록된 서비스만 허용.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-02-02      Jinhong Min      최초 생성
 * 2026-12-14      Jinhong Min      free-paths 제거(서비스는 검사 제외 경로만 상수로 관리), allowed-ips 추가
 * ==============================================
 */
@ConfigurationProperties(prefix = "nova.security")
public record NovaServiceSecurityProperties(
        String xGatewaySecret,
        @DefaultValue List<String> allowedIps
) {
    public NovaServiceSecurityProperties {
        allowedIps = allowedIps == null ? List.of() : List.copyOf(allowedIps);
    }

    /**
     * 보안 검사(시크릿·출처 IP)를 완전히 건너뛰는 경로인지 확인 (헬스체크·Swagger·정적 파일)
     * @param path 요청 URL 경로
     * @return true: 검사 생략, false: 검사 대상
     */
    public boolean isIgnoredPath(String path) {
        return SecurityConstants.SERVICE_IGNORED_PATH_PATTERNS.stream()
                .anyMatch(pattern -> PathUtils.match(pattern, path));
    }
}
