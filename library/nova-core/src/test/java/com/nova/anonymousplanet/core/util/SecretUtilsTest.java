package com.nova.anonymousplanet.core.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.core.util
 * fileName : SecretUtilsTest
 * author : Jinhong Min
 * date : 2026-12-12
 * description :
 * 시크릿 설정 확인(require)과 비교(matches) 검증
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-12      Jinhong Min      최초 생성
 * ==============================================
 */
class SecretUtilsTest {

    @ParameterizedTest(name = "\"{0}\" → 실패")
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    @DisplayName("설정이 비어 있으면 키 이름을 담은 예외로 실패한다")
    void requireFailsWhenBlank(String value) {
        assertThatThrownBy(() -> SecretUtils.require(value, "nova.security.x-gateway-secret"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("nova.security.x-gateway-secret");
    }

    @Test
    @DisplayName("설정이 있으면 그대로 돌려준다")
    void requireReturnsValue() {
        assertThat(SecretUtils.require("s3cret", "key")).isEqualTo("s3cret");
    }

    @Test
    @DisplayName("같은 값만 일치하고, 어느 한쪽이 null 이면 불일치")
    void matches() {
        assertThat(SecretUtils.matches("abc", "abc")).isTrue();
        assertThat(SecretUtils.matches("abc", "abd")).isFalse();
        assertThat(SecretUtils.matches("abc", "abcd")).isFalse();
        assertThat(SecretUtils.matches("abc", null)).isFalse();
        assertThat(SecretUtils.matches(null, null)).isFalse();
    }
}
