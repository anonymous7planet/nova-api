package com.nova.anonymousplanet.web.handler;

import com.nova.anonymousplanet.core.constant.DisplayTypeCode;
import com.nova.anonymousplanet.core.constant.error.CommonErrorCode;
import com.nova.anonymousplanet.core.constant.error.RemoteErrorCode;
import com.nova.anonymousplanet.core.exception.common.InvalidEnumCodeException;
import com.nova.anonymousplanet.core.exception.common.RemoteServiceException;
import com.nova.anonymousplanet.web.configuration.NovaLocaleAutoConfiguration;
import com.nova.anonymousplanet.web.locale.NovaLocaleResolver;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.web.handler
 * fileName : RestBaseExceptionHandlerI18nTest
 * author : Jinhong Min
 * date : 2026-12-11
 * description :
 * 오류 응답 메시지가 요청 언어(Accept-Language)에 맞게 나오는지 검증
 * - 메시지 파일에 있으면 그 언어, 없으면 ErrorCode의 한국어 메시지
 * - 서비스 오류 메시지 파일(i18n/errors)이 공통 파일(i18n/nova/errors)보다 우선
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-11      Jinhong Min      최초 생성
 * ==============================================
 */
class RestBaseExceptionHandlerI18nTest {

    private MockMvc mockMvc;

    @RestControllerAdvice
    static class TestExceptionHandler extends RestBaseExceptionHandler {
    }

    @RestController
    @RequestMapping("/i18n")
    static class TestController {

        @GetMapping("/enum")
        public String invalidEnum() {
            throw new InvalidEnumCodeException(DisplayTypeCode.class, "BAD");
        }

        @GetMapping("/custom")
        public String customMessage() {
            throw (InvalidEnumCodeException) new InvalidEnumCodeException(DisplayTypeCode.class, "BAD").userMessage("직접 지정한 문구");
        }

        @GetMapping("/remote")
        public String remote() {
            RemoteErrorCode remote = new RemoteErrorCode(HttpStatus.NOT_FOUND, "AUTH-404-01", "Member not found.", DisplayTypeCode.TOAST);
            throw new RemoteServiceException(remote, "AuthClient#getUser(Long)");
        }

        @GetMapping("/param")
        public String param(@RequestParam("age") int age) {
            return "ok";
        }

        @GetMapping("/boom")
        public String boom() {
            throw new IllegalStateException("unexpected");
        }
    }

    @BeforeEach
    void setUp() {
        TestExceptionHandler handler = new TestExceptionHandler();
        handler.setMessageSource(new NovaLocaleAutoConfiguration().messageSource()); // 빈이면 Spring이 넣어 주는 값

        NovaLocaleResolver localeResolver = new NovaLocaleResolver();

        mockMvc = MockMvcBuilders.standaloneSetup(new TestController())
                .setControllerAdvice(handler)
                .setLocaleResolver(localeResolver)
                .build();
    }

    @Test
    @DisplayName("영어 요청: 오류 메시지와 입력값 오류 항목이 영어로 나온다")
    void englishMessages() throws Exception {
        mockMvc.perform(get("/i18n/param").header("Accept-Language", "en-US"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value(CommonErrorCode.MISSING_PARAMETER.getCode()))
                .andExpect(jsonPath("$.error.message").value("A required request value is missing."))
                .andExpect(jsonPath("$.error.violations[0].message").value("This value is required."));
    }

    @Test
    @DisplayName("영어 요청: 메시지의 {} 자리에 값이 들어간다")
    void englishMessageWithArgs() throws Exception {
        mockMvc.perform(get("/i18n/enum").header("Accept-Language", "en"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.message").value("The field value is invalid. ([DisplayTypeCode] has no code [BAD].)"));
    }

    @Test
    @DisplayName("언어 헤더가 없으면 한국어(ErrorCode 기본 메시지)로 나온다")
    void koreanByDefault() throws Exception {
        mockMvc.perform(get("/i18n/param"))
                .andExpect(jsonPath("$.error.message").value(CommonErrorCode.MISSING_PARAMETER.getMessage()))
                .andExpect(jsonPath("$.error.violations[0].message").value("필수 값입니다."));
    }

    @Test
    @DisplayName("일본어·중국어 요청은 각 언어로 나온다")
    void japaneseAndChinese() throws Exception {
        mockMvc.perform(get("/i18n/param").header("Accept-Language", "ja-JP"))
                .andExpect(jsonPath("$.error.message").value("必須のリクエスト値がありません。"))
                .andExpect(jsonPath("$.error.violations[0].message").value("必須項目です。"));
        mockMvc.perform(get("/i18n/enum").header("Accept-Language", "zh-CN"))
                .andExpect(jsonPath("$.error.message").value("字段值无效。（[DisplayTypeCode]中不存在代码[BAD]。）"));
    }

    @Test
    @DisplayName("지원하지 않는 언어(프랑스어)는 한국어 기본 메시지로 나온다")
    void unsupportedLanguageFallsBackToKorean() throws Exception {
        mockMvc.perform(get("/i18n/enum").header("Accept-Language", "fr"))
                .andExpect(jsonPath("$.error.message").value("필드의 값이 유효하지 않습니다.([DisplayTypeCode]에 코드 [BAD]가 존재하지 않습니다.)"));
    }

    @Test
    @DisplayName("서비스 메시지 파일에 같은 키가 있으면 공통 메시지 대신 그것을 쓴다")
    void serviceMessagesOverrideCommon() throws Exception {
        mockMvc.perform(get("/i18n/boom").header("Accept-Language", "en"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.error.message").value("Service override: something went wrong."));
    }

    @Test
    @DisplayName("userMessage(...)로 직접 지정한 문구는 언어와 관계없이 그대로 쓴다")
    void customUserMessageIsKept() throws Exception {
        mockMvc.perform(get("/i18n/custom").header("Accept-Language", "en"))
                .andExpect(jsonPath("$.error.message").value("직접 지정한 문구"));
    }

    @Test
    @DisplayName("원격 서비스 오류는 원격 서비스가 만든 메시지를 그대로 전달한다")
    void remoteMessageIsKept() throws Exception {
        mockMvc.perform(get("/i18n/remote").header("Accept-Language", "en"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.message").value("Member not found."));
    }
}
