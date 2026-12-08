package com.nova.anonymousplanet.core.constant.error;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.core.constant.error
 * fileName : ErrorCodeVerifier
 * author : Jinhong Min
 * date : 2026-12-08
 * description :
 * ErrorCode enum이 코드 규칙(ErrorCode Javadoc 참고)을 지키는지 검사한다. 각 모듈의 테스트에서 사용한다.
 * - 코드 형식: {모듈}-{HTTP 상태 3자리}-{순번 2자리}, 모듈 접두사 일치
 * - 코드의 HTTP 상태 == status 필드
 * - enum 안에서 코드 중복 없음 (모듈 접두사가 다르므로 모듈별 검사로 전사 유일성 보장)
 * - message / logMessage / displayType 누락 없음
 * - 사용자 메시지의 {} 개수 <= 로그 메시지의 {} 개수 (messageArgs가 두 템플릿에 같은 순서로 들어가므로)
 *
 * 사용 예 (테스트)
 * assertEquals(List.of(), ErrorCodeVerifier.verify(AuthErrorCode.class, "AUTH"));
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-08      Jinhong Min      최초 생성
 * ==============================================
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class ErrorCodeVerifier {

    private static final Pattern CODE_PATTERN = Pattern.compile("^([A-Z]+)-(\\d{3})-(\\d{2})$");
    private static final Pattern PLACEHOLDER = Pattern.compile("\\{}");

    /**
     * @param enumType   검사할 ErrorCode enum
     * @param modulePrefix 기대하는 모듈 접두사 (예: AUTH)
     * @return 규칙 위반 목록 (없으면 빈 리스트)
     */
    public static <E extends Enum<E> & ErrorCode> List<String> verify(Class<E> enumType, String modulePrefix) {
        List<String> violations = new ArrayList<>();
        Map<String, String> seen = new HashMap<>();

        for (E errorCode : enumType.getEnumConstants()) {
            String name = enumType.getSimpleName() + "." + errorCode.name();
            String code = errorCode.getCode();

            if (code == null || code.isBlank()) {
                violations.add(name + ": code가 비어 있음");
                continue;
            }

            Matcher matcher = CODE_PATTERN.matcher(code);
            if (!matcher.matches()) {
                violations.add(name + ": 코드 형식 오류 (" + code + "), 기대 형식 " + modulePrefix + "-{HTTP 상태}-{순번 2자리}");
            } else {
                if (!matcher.group(1).equals(modulePrefix)) {
                    violations.add(name + ": 모듈 접두사 불일치 (" + code + "), 기대 " + modulePrefix);
                }
                if (errorCode.getStatus() == null || Integer.parseInt(matcher.group(2)) != errorCode.getStatus().value()) {
                    violations.add(name + ": 코드의 HTTP 상태와 status 불일치 (" + code + " / " + errorCode.getStatus() + ")");
                }
            }

            String duplicated = seen.putIfAbsent(code, name);
            if (duplicated != null) {
                violations.add(name + ": 코드 중복 (" + code + ", " + duplicated + "와 동일)");
            }

            if (isBlank(errorCode.getMessage())) {
                violations.add(name + ": message가 비어 있음");
            }
            if (isBlank(errorCode.getLogMessage())) {
                violations.add(name + ": logMessage가 비어 있음");
            }
            if (errorCode.getDisplayType() == null) {
                violations.add(name + ": displayType이 비어 있음");
            }

            int userPlaceholders = countPlaceholders(errorCode.getMessage());
            int logPlaceholders = countPlaceholders(errorCode.getLogMessage());
            if (userPlaceholders > logPlaceholders) {
                violations.add(name + ": 사용자 메시지의 {} 개수(" + userPlaceholders + ")가 로그 메시지(" + logPlaceholders + ")보다 많음");
            }
        }
        return violations;
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static int countPlaceholders(String template) {
        if (template == null) {
            return 0;
        }
        Matcher matcher = PLACEHOLDER.matcher(template);
        int count = 0;
        while (matcher.find()) {
            count++;
        }
        return count;
    }
}
