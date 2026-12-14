package com.nova.anonymousplanet.gateway.util;

import org.springframework.security.util.matcher.InetAddressMatcher;
import org.springframework.security.util.matcher.InetAddressMatchers;

import java.net.InetSocketAddress;
import java.util.ArrayList;
import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.gateway.util
 * fileName : ClientIpResolver
 * author : Jinhong Min
 * date : 2026-12-14
 * description :
 * 실제 클라이언트 IP를 정한다. X-Forwarded-For(XFF)는 "믿을 수 있는 프록시"가 붙인 부분만 믿는다.
 * - XFF 는 요청이 거쳐 온 IP 목록이다. 맨 앞 값은 클라이언트가 마음대로 적을 수 있어서 그대로 믿으면 IP를 속일 수 있다.
 * - 규칙
 *   1. 실제 접속한 쪽(TCP 상대) IP가 믿을 수 있는 프록시가 아니면 → 그 IP가 클라이언트다 (XFF 무시)
 *   2. 믿을 수 있는 프록시면 → XFF 를 오른쪽(가장 최근)부터 읽어, 믿을 수 있는 프록시가 아닌 첫 IP가 클라이언트다
 *   3. XFF 가 모두 믿을 수 있는 프록시면 → XFF 맨 왼쪽 값
 * - 믿을 수 있는 프록시는 nova.gateway.trusted-proxies (IP 또는 CIDR, 예: 10.0.0.0/8) 로 정한다. 기본은 없음.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-14      Jinhong Min      최초 생성 (기존 ClientUtils 의 "XFF 첫 값 신뢰" 대체)
 * ==============================================
 */
public class ClientIpResolver {

    public static final String UNKNOWN = "unknown";

    private final List<InetAddressMatcher> trustedProxies;

    public ClientIpResolver(List<String> trustedProxies) {
        this.trustedProxies = trustedProxies == null ? List.of()
                : trustedProxies.stream().filter(s -> s != null && !s.isBlank()).map(String::trim).map(InetAddressMatchers::fromIpAddress).toList();
    }

    /**
     * @param remoteAddress 실제 접속한 쪽 주소 (server.forward-headers-strategy: none 이어야 진짜 TCP 상대다)
     * @param forwardedFor  X-Forwarded-For 헤더 값들 (여러 줄일 수 있음)
     */
    public String resolve(InetSocketAddress remoteAddress, List<String> forwardedFor) {
        String peer = remoteAddress != null && remoteAddress.getAddress() != null
                ? remoteAddress.getAddress().getHostAddress() : null;
        if (peer == null) {
            return UNKNOWN;
        }
        if (!isTrusted(peer)) {
            return peer;
        }
        List<String> hops = parse(forwardedFor);
        for (int i = hops.size() - 1; i >= 0; i--) {
            String hop = hops.get(i);
            if (!isTrusted(hop)) {
                return hop;
            }
        }
        return hops.isEmpty() ? peer : hops.get(0);
    }

    boolean isTrusted(String ip) {
        for (InetAddressMatcher matcher : trustedProxies) {
            try {
                if (matcher.matches(ip)) {
                    return true;
                }
            } catch (RuntimeException e) {
                return false; // IP 형식이 아닌 값 (예: unknown, 호스트 이름)
            }
        }
        return false;
    }

    /** "a, b" 형태 여러 줄을 하나의 목록으로. IP 형식이 아닌 값을 만나면 그 앞(왼쪽)은 버린다 (믿을 수 없는 구간) */
    static List<String> parse(List<String> forwardedFor) {
        List<String> hops = new ArrayList<>();
        if (forwardedFor == null) {
            return hops;
        }
        for (String line : forwardedFor) {
            if (line == null) {
                continue;
            }
            for (String part : line.split(",")) {
                String ip = part.trim();
                if (!ip.isEmpty()) {
                    hops.add(ip);
                }
            }
        }
        for (int i = hops.size() - 1; i >= 0; i--) {
            if (!looksLikeIp(hops.get(i))) {
                return new ArrayList<>(hops.subList(i + 1, hops.size()));
            }
        }
        return hops;
    }

    static boolean looksLikeIp(String value) {
        return value.matches("[0-9.]{7,15}") || (value.contains(":") && value.matches("[0-9a-fA-F:.]+"));
    }
}
