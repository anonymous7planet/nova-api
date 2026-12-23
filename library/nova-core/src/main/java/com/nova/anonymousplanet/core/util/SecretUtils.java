package com.nova.anonymousplanet.core.util;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.core.util
 * fileName : SecretUtils
 * author : Jinhong Min
 * date : 2026-12-12
 * description :
 * 시크릿(게이트웨이 시크릿, 앱 식별 키 등) 공통 처리
 * - require: 설정이 비어 있으면 서버 시작 단계에서 바로 실패시킨다 (기본값으로 조용히 동작하지 않도록)
 * - matches: 걸리는 시간으로 값을 추측할 수 없도록 고정 시간 비교를 한다
 * 시크릿 값은 예외 메시지·로그에 넣지 않는다 (설정 키 이름만 넣는다)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-12      Jinhong Min      최초 생성
 * 2026-12-23      Jinhong Min      require: 환경 변수가 없어 풀리지 않은 ${...} 글자도 거부
 * ==============================================
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class SecretUtils {

    /**
     * 시크릿 설정이 있는지 확인한다.
     * 설정에 ${ENV_NAME} 으로 적었는데 환경 변수가 없으면, @ConfigurationProperties 에는 그 글자가 그대로 들어온다.
     * 공개된 글자가 시크릿으로 쓰이지 않도록 이것도 "없음"으로 본다.
     *
     * @param value       설정 값
     * @param propertyKey 설정 키 (오류 메시지용, 예: nova.security.x-gateway-secret)
     * @return 설정 값
     * @throws IllegalStateException 값이 비어 있거나 풀리지 않은 ${...} 이면
     */
    public static String require(String value, String propertyKey) {
        if (value == null || value.isBlank() || value.contains("${")) {
            throw new IllegalStateException("[" + propertyKey + "] 설정이 없습니다. "
                    + "설정 저장소(nova-api-config) 또는 환경 변수에 값을 넣어 주세요. 보안상 기본값은 두지 않습니다.");
        }
        return value;
    }

    /**
     * 두 시크릿이 같은지 고정 시간으로 비교한다. 어느 한쪽이 null 이면 false.
     */
    public static boolean matches(String expected, String actual) {
        if (expected == null || actual == null) {
            return false;
        }
        return MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8), actual.getBytes(StandardCharsets.UTF_8));
    }
}
