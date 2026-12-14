package com.nova.anonymousplanet.security.provider;

import com.nova.anonymousplanet.core.constant.LogContextCode;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.web.util.matcher.IpAddressMatcher;

import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.security.provider
 * fileName : TrustedSourceVerifier
 * author : Jinhong Min
 * date : 2026-12-14
 * description :
 * 서비스 포트로 들어온 요청이 "믿을 수 있는 출처"에서 왔는지 확인한다.
 * 아래 셋 중 하나면 허용한다.
 *  1. Eureka 에 등록된 게이트웨이 인스턴스 IP  (GatewayIpProvider)
 *  2. Eureka 에 등록된 서비스 인스턴스 IP + X-Service-Name 헤더 일치 (DiscoveryIpProvider, 서비스 간 호출)
 *  3. 설정 nova.security.allowed-ips 에 적힌 IP·CIDR (local·dev 직접 호출용, Spring Security 표준 IpAddressMatcher 사용)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-14      Jinhong Min      최초 생성
 * ==============================================
 */
@Slf4j
public class TrustedSourceVerifier {

    private final GatewayIpProvider gatewayIpProvider;
    private final DiscoveryIpProvider discoveryIpProvider;
    private final List<IpAddressMatcher> allowedIpMatchers;

    public TrustedSourceVerifier(GatewayIpProvider gatewayIpProvider,
                                 DiscoveryIpProvider discoveryIpProvider,
                                 List<String> allowedIps) {
        this.gatewayIpProvider = gatewayIpProvider;
        this.discoveryIpProvider = discoveryIpProvider;
        // 잘못된 IP·CIDR 표기는 IpAddressMatcher 생성 시 IllegalArgumentException → 시작 단계에서 실패한다
        this.allowedIpMatchers = allowedIps.stream()
                .map(String::trim)
                .filter(ip -> !ip.isEmpty())
                .map(IpAddressMatcher::new)
                .toList();
        if (!allowedIpMatchers.isEmpty()) {
            log.info(">>>> [TrustedSourceVerifier] 직접 호출 허용 IP: {}", allowedIps);
        }
    }

    public boolean isTrusted(HttpServletRequest request) {
        String remoteAddr = request.getRemoteAddr();
        String serviceId = request.getHeader(LogContextCode.SERVICE_NAME.getHeaderKey());
        return gatewayIpProvider.isGatewayIp(remoteAddr)
                || discoveryIpProvider.isTrustedService(remoteAddr, serviceId)
                || isAllowedIp(remoteAddr);
    }

    boolean isAllowedIp(String remoteAddr) {
        if (remoteAddr == null || remoteAddr.isBlank()) {
            return false;
        }
        return allowedIpMatchers.stream().anyMatch(matcher -> matcher.matches(remoteAddr));
    }
}
