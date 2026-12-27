package com.nova.anonymousplanet.member.validation;

import com.nova.anonymousplanet.web.validation.ValidationMessageVerifier;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.validation
 * fileName : ValidationMessageTest
 * author : Jinhong Min
 * date : 2026-12-27
 * description : 요청 검증 문구가 키로 적혀 있고 번역이 있는지 확인
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-27      Jinhong Min      최초 생성
 * ==============================================
 */
class ValidationMessageTest {

    @Test
    @DisplayName("요청 검증 문구는 키로 적고, 4개 언어 파일에 모두 있다")
    void allMessagesTranslated() {
        assertThat(ValidationMessageVerifier.verify("com.nova.anonymousplanet.member")).isEmpty();
    }
}
