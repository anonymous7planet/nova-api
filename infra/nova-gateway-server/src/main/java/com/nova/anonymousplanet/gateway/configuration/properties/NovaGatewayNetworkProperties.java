package com.nova.anonymousplanet.gateway.configuration.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.gateway.configuration.properties
 * fileName : NovaGatewayNetworkProperties
 * author : Jinhong Min
 * date : 2026-12-14
 * description :
 * 게이트웨이 네트워크 설정 (nova.gateway.*)
 * - trustedProxies: 게이트웨이 앞의 로드밸런서·프록시 IP 또는 CIDR. 이 주소에서 온 요청만 X-Forwarded-For 를 믿는다.
 *   비어 있으면(기본) X-Forwarded-For 를 무시하고 실제 접속 IP를 클라이언트 IP로 쓴다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-14      Jinhong Min      최초 생성
 * ==============================================
 */
@ConfigurationProperties(prefix = "nova.gateway")
public record NovaGatewayNetworkProperties(
        @DefaultValue List<String> trustedProxies
) {
    public NovaGatewayNetworkProperties {
        trustedProxies = trustedProxies == null ? List.of() : List.copyOf(trustedProxies);
    }
}
