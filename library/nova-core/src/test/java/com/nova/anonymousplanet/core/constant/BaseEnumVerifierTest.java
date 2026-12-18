package com.nova.anonymousplanet.core.constant;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * BaseEnumVerifier가 규칙 위반을 찾아내는지 검사
 */
class BaseEnumVerifierTest {

    @Getter
    @RequiredArgsConstructor
    enum GoodCode implements BaseEnum<String> {
        A("A", "에이"),
        B("B", "비")
        ;

        private final String code;
        private final String desc;

        @Override
        public String getName() {
            return this.name();
        }

        public static GoodCode fromCode(String code) {
            return A.code.equals(code) ? A : B.code.equals(code) ? B : null;
        }
    }

    @Getter
    @RequiredArgsConstructor
    enum BadCode implements BaseEnum<String> {
        A("X", "에이"),
        B("X", " "),
        C("", "씨")
        ;

        private final String code;
        private final String desc;

        @Override
        public String getName() {
            return "다른이름";
        }
    }

    @Test
    @DisplayName("규칙을 지키면 위반이 없다")
    void good() {
        assertThat(BaseEnumVerifier.verify(GoodCode.class)).isEmpty();
    }

    @Test
    @DisplayName("fromCode 없음, 코드 중복·누락, 설명 누락, 이름 불일치를 모두 찾는다")
    void bad() {
        assertThat(BaseEnumVerifier.verify(BadCode.class))
                .anyMatch(v -> v.contains("fromCode(code) 메서드가 없음"))
                .anyMatch(v -> v.contains("BadCode.B: code 중복"))
                .anyMatch(v -> v.contains("BadCode.B: desc가 비어 있음"))
                .anyMatch(v -> v.contains("BadCode.C: code가 비어 있음"))
                .anyMatch(v -> v.contains("BadCode.A: getName()이 상수 이름과 다름"));
    }
}
