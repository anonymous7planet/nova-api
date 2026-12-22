package com.nova.anonymousplanet.gateway.configuration.properties;

import com.nova.anonymousplanet.core.constant.SecurityConstants;
import com.nova.anonymousplanet.core.util.PathUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.gateway.configuration.properties
 * fileName : NovaGatewaySecurityProperties
 * author : Jinhong Min
 * date : 2026-01-20
 * description : 게이트웨이가 로그인(JWT 확인) 없이 통과시키는 주소 목록 (nova.security.free-paths)
 * - 업무 API 공개 주소(로그인·가입·공통 코드 등)는 설정 저장소의 nova-gateway-server.yml 에서만 관리한다.
 * - 헬스체크·Swagger·정적 파일은 코드(SecurityConstants.SYSTEM_FREE_PATH_PATTERNS)에서 따로 허용한다.
 * - 주소는 게이트웨이 주소 기준으로 적는다. 예: /api/auth/v1/login, /api/system/v1/codes/**
 * - 목록이 비어 있으면 업무 API는 모두 로그인이 필요하다 (열리지 않고 닫히는 쪽으로 실패).
 * - 너무 넓은 주소는 시작할 때 막는다: /** 앞 부분이 /api/{서비스}/v{n}/{자원} 보다 짧으면 실패 (예: /**, /api/**, /api/auth/**)
 *
 * @param freePaths 로그인 없이 통과시키는 주소 (nova.security.free-paths)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-01-20      Jinhong Min      최초 생성
 * 2026-12-22      Jinhong Min      코드 고정 주소 삭제, 업무 API 공개 주소는 설정에서만 관리, 너무 넓은 주소 검사 추가
 * ==============================================
 */
@Slf4j
@ConfigurationProperties(prefix = "nova.security")
public record NovaGatewaySecurityProperties(
        @DefaultValue List<String> freePaths
) {
    /** /** 앞에 있어야 하는 최소 경로 단계 수: /api/{서비스}/v{n}/{자원} */
    private static final int MIN_SEGMENTS_BEFORE_DOUBLE_WILDCARD = 4;

    public NovaGatewaySecurityProperties {
        freePaths = (freePaths == null) ? List.of() : freePaths.stream()
                .filter(path -> path != null && !path.isBlank())
                .map(String::trim)
                .toList();
        freePaths.forEach(NovaGatewaySecurityProperties::requireNarrowEnough);
        // record는 @PostConstruct를 못 쓰므로 생성 시점에 로그를 찍는다
        log.info("[NovaGatewaySecurityProperties] 로그인 없이 통과시키는 주소: {}", freePaths);
    }

    /**
     * 실제로 로그인 없이 통과시키는 전체 주소 (인프라 경로 + 설정 목록)
     */
    public List<String> getFinalFreePaths() {
        return Stream.concat(SecurityConstants.SYSTEM_FREE_PATH_PATTERNS.stream(), freePaths.stream())
                .distinct()
                .toList();
    }

    /**
     * 요청된 경로가 로그인 없이 통과하는 주소인지 확인
     * @param path 요청 URL 경로
     * @return true: 통과, false: 로그인 필요
     */
    public boolean isFreePath(String path) {
        return getFinalFreePaths().stream()
                .anyMatch(pattern -> PathUtils.match(pattern, path));
    }

    /**
     * /** 로 끝나는 주소가 너무 넓으면 시작을 막는다 (실수로 전체 API를 여는 것을 막기 위해)
     */
    private static void requireNarrowEnough(String path) {
        int index = path.indexOf("**");
        if (index < 0) {
            return;
        }
        long segments = Arrays.stream(path.substring(0, index).split("/"))
                .filter(segment -> !segment.isBlank())
                .count();
        if (segments < MIN_SEGMENTS_BEFORE_DOUBLE_WILDCARD) {
            throw new IllegalArgumentException("nova.security.free-paths 의 '" + path
                    + "' 는 너무 넓습니다. /** 앞에 /api/{서비스}/v{n}/{자원} 까지 적어야 합니다. (예: /api/system/v1/codes/**)");
        }
    }
}
