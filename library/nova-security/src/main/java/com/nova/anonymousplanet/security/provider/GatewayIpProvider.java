package com.nova.anonymousplanet.security.provider;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.client.ServiceInstance;
import org.springframework.cloud.client.discovery.DiscoveryClient;
import org.springframework.scheduling.annotation.Scheduled;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.security.provider
 * fileName : GatewayIpProvider
 * author : Jinhong Min
 * date : 2025-11-04
 * description :
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2025-11-04      Jinhong Min      최초 생성
 * 2026-12-14      Jinhong Min      하드코딩 IP(172.30.1.96, 127.0.0.1) 제거, 목록 교체를 스레드 안전하게
 * ==============================================
 */
@Slf4j
@RequiredArgsConstructor
public class GatewayIpProvider {
    /** 게이트웨이의 spring.application.name */
    public static final String GATEWAY_SERVICE_ID = "nova-gateway-server";

    private final DiscoveryClient discoveryClient;

    private volatile Set<String> gatewayIps = Set.of();

    /**
     * Eureka에 등록된 gateway 인스턴스들의 IP 목록을 주기적으로 갱신
     */
    @Scheduled(fixedDelay = 30000, initialDelay = 0) // initialDelay=0을 추가하여 즉시 실행
    public void refreshGatewayIps() {
        try {
            List<ServiceInstance> instances = discoveryClient.getInstances(GATEWAY_SERVICE_ID);
            Set<String> newIps = new HashSet<>();

            for (ServiceInstance instance : instances) {
                newIps.add(instance.getHost());
            }

            // 개발 PC 등 직접 호출 허용 IP는 코드에 두지 않고 설정(nova.security.allowed-ips)으로 관리한다 (TrustedSourceVerifier)

            gatewayIps = Set.copyOf(newIps); // 조회 중인 요청 스레드와 충돌하지 않도록 통째로 교체

            log.debug("Updated Gateway IPs: {}", gatewayIps);
        } catch (Exception e) {
            log.error("Failed to refresh gateway IP list from discovery: {}", e.getMessage());
        }
    }

    public boolean isGatewayIp(String ip) {
        return gatewayIps.contains(ip);
    }
}
