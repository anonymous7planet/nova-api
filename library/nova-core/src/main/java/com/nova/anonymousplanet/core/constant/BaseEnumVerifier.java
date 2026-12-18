package com.nova.anonymousplanet.core.constant;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.core.constant
 * fileName : BaseEnumVerifier
 * author : Jinhong Min
 * date : 2026-12-18
 * description :
 * 코드 Enum(BaseEnum)이 형식 규칙을 지키는지 검사한다. 각 모듈의 테스트에서 사용한다.
 * - code·desc 누락 없음
 * - enum 안에서 code 중복 없음
 * - getName()은 Enum 상수 이름과 같음
 * - JSON 요청용 static fromCode(code)가 있고, code로 원래 상수를 되돌려 줌
 *
 * 사용 예 (테스트)
 * assertEquals(List.of(), BaseEnumVerifier.verify(GenderCode.class));
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-18      Jinhong Min      최초 생성
 * ==============================================
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class BaseEnumVerifier {

    /**
     * @param enumType 검사할 코드 Enum
     * @return 규칙 위반 목록 (없으면 빈 리스트)
     */
    public static <E extends Enum<E> & BaseEnum<?>> List<String> verify(Class<E> enumType) {
        List<String> violations = new ArrayList<>();
        Map<Object, String> seen = new HashMap<>();
        Method fromCode = findFromCode(enumType);
        if (fromCode == null) {
            violations.add(enumType.getSimpleName() + ": static fromCode(code) 메서드가 없음");
        }

        for (E constant : enumType.getEnumConstants()) {
            String name = enumType.getSimpleName() + "." + constant.name();
            Object code = constant.getCode();

            if (code == null || code.toString().isBlank()) {
                violations.add(name + ": code가 비어 있음");
                continue;
            }
            if (constant.getDesc() == null || constant.getDesc().isBlank()) {
                violations.add(name + ": desc가 비어 있음");
            }
            if (!constant.name().equals(constant.getName())) {
                violations.add(name + ": getName()이 상수 이름과 다름 (" + constant.getName() + ")");
            }
            String duplicated = seen.putIfAbsent(code, name);
            if (duplicated != null) {
                violations.add(name + ": code 중복 (" + code + ", " + duplicated + "와 같음)");
            }
            if (fromCode != null && !constant.equals(invoke(fromCode, code))) {
                violations.add(name + ": fromCode(" + code + ")가 이 상수를 돌려주지 않음");
            }
        }
        return violations;
    }

    private static Method findFromCode(Class<?> enumType) {
        for (Method method : enumType.getDeclaredMethods()) {
            if (method.getName().equals("fromCode") && method.getParameterCount() == 1
                    && java.lang.reflect.Modifier.isStatic(method.getModifiers())
                    && method.getReturnType().equals(enumType)) {
                return method;
            }
        }
        return null;
    }

    private static Object invoke(Method method, Object code) {
        try {
            return method.invoke(null, code);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }
}
