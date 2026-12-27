package com.nova.anonymousplanet.member.exception;

import com.nova.anonymousplanet.core.constant.error.ErrorCodeVerifier;
import com.nova.anonymousplanet.core.constant.error.ErrorMessageFileVerifier;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.exception
 * fileName : MemberErrorCodeTest
 * author : Jinhong Min
 * date : 2026-12-27
 * description : MemberErrorCode 코드 규칙과 번역 확인
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-27      Jinhong Min      최초 생성
 * ==============================================
 */
class MemberErrorCodeTest {

    @Test
    @DisplayName("MemberErrorCode는 에러 코드 규칙을 지킨다")
    void followsErrorCodeConvention() {
        List<String> violations = ErrorCodeVerifier.verify(MemberErrorCode.class, "MEMBER");
        assertEquals(List.of(), violations, () -> String.join(System.lineSeparator(), violations));
    }

    @Test
    @DisplayName("오류 메시지 번역 파일(i18n/errors_en·ja·zh)이 MemberErrorCode와 맞는다")
    void translationsMatchErrorCodes() {
        List<String> violations = ErrorMessageFileVerifier.verify(MemberErrorCode.class, "MEMBER", "i18n/errors");
        assertEquals(List.of(), violations, () -> String.join(System.lineSeparator(), violations));
    }
}
