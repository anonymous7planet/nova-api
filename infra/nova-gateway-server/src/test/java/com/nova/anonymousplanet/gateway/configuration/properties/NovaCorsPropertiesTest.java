package com.nova.anonymousplanet.gateway.configuration.properties;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** CORS 설정 값 (nova.cors) */
class NovaCorsPropertiesTest {

    @ParameterizedTest
    @ValueSource(strings = {"*", "http://*", "https://*", "https://*:8080", "*:[8080,8081]", "https://*/"})
    @DisplayName("모든 사이트를 뜻하는 값은 시작할 때 실패한다")
    void anyOriginRejected(String origin) {
        assertThatThrownBy(() -> new NovaCorsProperties(List.of("http://localhost:3000", origin), false))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining(origin);
    }

    @Test
    @DisplayName("정확한 주소와 범위를 정한 패턴은 받고, 빈 값은 무시하고, 앞뒤 공백과 중복은 지운다")
    void normalize() {
        NovaCorsProperties properties = new NovaCorsProperties(
                Arrays.asList(" http://localhost:3000 ", "", null, "https://*.nova.app", "http://localhost:3000"), false);

        assertThat(properties.allowedOrigins()).containsExactly("http://localhost:3000", "https://*.nova.app");
    }

    @Test
    @DisplayName("목록이 없으면 빈 목록이다 (다른 주소는 모두 거부)")
    void emptyByDefault() {
        assertThat(new NovaCorsProperties(null, false).allowedOrigins()).isEmpty();
    }
}
