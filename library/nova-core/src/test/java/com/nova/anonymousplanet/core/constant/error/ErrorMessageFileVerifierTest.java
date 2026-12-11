package com.nova.anonymousplanet.core.constant.error;

import com.nova.anonymousplanet.core.constant.DisplayTypeCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.core.constant.error
 * fileName : ErrorMessageFileVerifierTest
 * author : Jinhong Min
 * date : 2026-12-11
 * description :
 * ErrorMessageFileVerifier 가 번역 파일의 빠진 키·남은 키·{} 개수 차이·한국어 파일의 키를 잡아내는지 검증
 * (테스트용 파일: src/test/resources/i18n/verifier-test/errors_*.properties)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-11      Jinhong Min      최초 생성
 * ==============================================
 */
class ErrorMessageFileVerifierTest {

    @Getter
    @RequiredArgsConstructor
    enum SampleErrorCode implements ErrorCode {
        NOT_FOUND(HttpStatus.NOT_FOUND, "SAMPLE-404-01", "없습니다.", "없음", DisplayTypeCode.TOAST),
        WITH_ARG(HttpStatus.BAD_REQUEST, "SAMPLE-400-01", "[{}] 값이 틀렸습니다.", "값 오류 {}", DisplayTypeCode.TOAST),
        MISSING(HttpStatus.BAD_REQUEST, "SAMPLE-400-02", "번역이 없습니다.", "번역 없음", DisplayTypeCode.TOAST);

        private final HttpStatus status;
        private final String code;
        private final String message;
        private final String logMessage;
        private final DisplayTypeCode displayType;

        @Override
        public String getName() {
            return name();
        }
    }

    @Test
    @DisplayName("빠진 키, enum 에 없는 키, {} 개수 차이, 없는 파일, 한국어 파일의 키를 모두 알려 준다")
    void reportsEveryProblem() {
        List<String> violations = ErrorMessageFileVerifier.verify(SampleErrorCode.class, "SAMPLE", "i18n/verifier-test/errors");

        assertThat(violations).containsExactlyInAnyOrder(
                "i18n/verifier-test/errors_ko.properties: 한국어 원본은 ErrorCode 입니다. 키를 지우세요 - error.SAMPLE-404-01",
                "i18n/verifier-test/errors_en.properties: 번역 없음 - error.SAMPLE-400-02",
                "i18n/verifier-test/errors_en.properties: {} 개수가 한국어 메시지와 다름 - error.SAMPLE-400-01 (0 != 1)",
                "i18n/verifier-test/errors_en.properties: SampleErrorCode에 없는 코드 - error.SAMPLE-500-99",
                "i18n/verifier-test/errors_ja.properties: 파일이 없음",
                "i18n/verifier-test/errors_zh.properties: 파일이 없음");
    }

    @Test
    @DisplayName("다른 모듈 접두사의 키(공통 문구 덮어쓰기)는 남은 키로 보지 않는다")
    void ignoresOtherModuleKeys() {
        List<String> violations = ErrorMessageFileVerifier.verify(SampleErrorCode.class, "SAMPLE", "i18n/verifier-test/errors");

        assertThat(violations).noneMatch(v -> v.contains("COMMON-"));
    }
}
