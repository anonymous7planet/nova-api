package com.nova.anonymousplanet.web.validation;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ValidationMessageVerifierTest {

    @Test
    @DisplayName("키로 적은 문구와 검증 라이브러리 기본 문구는 통과한다")
    void ok() {
        assertThat(ValidationMessageVerifier.verify("com.nova.anonymousplanet.web.validation.fixture.ok")).isEmpty();
    }

    @Test
    @DisplayName("직접 쓴 문구와 언어 파일에 없는 키를 찾아낸다")
    void bad() {
        List<String> violations = ValidationMessageVerifier.verify("com.nova.anonymousplanet.web.validation.fixture.bad");

        assertThat(violations).filteredOn(v -> v.contains("문구를 직접 썼습니다")).hasSize(2)
                .anyMatch(v -> v.contains("BadRequest.name @NotBlank"))
                .anyMatch(v -> v.contains("BadRequest.isValid() @AssertTrue"));
        assertThat(violations).filteredOn(v -> v.contains("violation.nothing.here 키가")).hasSize(4);
        assertThat(violations).hasSize(6);
    }

    @Test
    @DisplayName("공통 모듈(nova-core)의 검증 문구는 규칙을 지킨다")
    void core() {
        assertThat(ValidationMessageVerifier.verify("com.nova.anonymousplanet.core.model")).isEmpty();
    }
}
