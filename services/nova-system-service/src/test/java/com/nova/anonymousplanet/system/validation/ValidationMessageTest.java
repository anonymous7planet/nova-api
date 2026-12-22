package com.nova.anonymousplanet.system.validation;

import com.nova.anonymousplanet.web.validation.ValidationMessageVerifier;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ValidationMessageTest {

    @Test
    @DisplayName("요청 검증 문구는 키로 적고, 4개 언어 파일에 모두 있다")
    void allMessagesTranslated() {
        assertThat(ValidationMessageVerifier.verify("com.nova.anonymousplanet.system")).isEmpty();
    }
}
