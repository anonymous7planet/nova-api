package com.nova.anonymousplanet.web.handler;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import java.time.LocalDate;
import org.hamcrest.Matchers;
import jakarta.validation.constraints.NotNull;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.MultipartFile;
import java.util.List;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import com.nova.anonymousplanet.core.constant.DisplayTypeCode;
import com.nova.anonymousplanet.core.constant.error.CommonErrorCode;
import com.nova.anonymousplanet.core.constant.error.RemoteErrorCode;
import com.nova.anonymousplanet.core.exception.common.InvalidEnumCodeException;
import com.nova.anonymousplanet.core.exception.common.RemoteServiceException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.*;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * RestBaseExceptionHandler: 예외별 HTTP 상태와 표준 에러 응답(NovaResponse.error) 형식 검사
 */
class RestBaseExceptionHandlerTest {

    private MockMvc mockMvc;

    @RestControllerAdvice
    static class TestExceptionHandler extends RestBaseExceptionHandler {
    }

    record SignupRequest(
            @NotBlank(message = "닉네임은 필수입니다.") String nickname,
            @Email(message = "이메일 형식이 아닙니다.") String email) {
    }

    @RestController
    @RequestMapping("/test")
    static class TestController {

        record SearchRequest(@NotNull(message = "필수") Integer age, LocalDate from) {
        }

        @GetMapping("/enum")
        public String invalidEnum() {
            throw new InvalidEnumCodeException(DisplayTypeCode.class, "BAD");
        }

        @GetMapping("/remote")
        public String remote() {
            RemoteErrorCode remote = new RemoteErrorCode(HttpStatus.NOT_FOUND, "AUTH-404-01", "회원 정보를 찾을 수 없습니다.", DisplayTypeCode.TOAST);
            throw new RemoteServiceException(remote, "AuthClient#getUser(Long)");
        }

        @GetMapping("/param")
        public String param(@RequestParam("age") int age) {
            return "ok";
        }

        @GetMapping("/query")
        public String query(@Valid @ModelAttribute SearchRequest request) {
            return "ok";
        }

        @PostMapping("/body")
        public String body(@Valid @RequestBody SignupRequest request) {
            return "ok";
        }

        @GetMapping("/boom")
        public String boom() {
            throw new IllegalStateException("unexpected");
        }

        @PostMapping("/upload")
        public String upload(@RequestPart("files") List<MultipartFile> files) {
            return "ok";
        }

        @GetMapping("/broken-multipart")
        public String brokenMultipart() {
            throw new MultipartException("Failed to parse multipart servlet request");
        }
    }

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new TestController())
                .setControllerAdvice(new TestExceptionHandler())
                .build();
    }

    @Test
    @DisplayName("NovaApplicationException은 ErrorCode의 상태와 messageArgs가 반영된 메시지로 응답한다")
    void novaException() throws Exception {
        mockMvc.perform(get("/test/enum"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.data").doesNotExist())
                .andExpect(jsonPath("$.error.code").value(CommonErrorCode.INVALID_ENUM_VALUE.getCode()))
                .andExpect(jsonPath("$.error.message").value("필드의 값이 유효하지 않습니다.([DisplayTypeCode]에 코드 [BAD]가 존재하지 않습니다.)"))
                .andExpect(jsonPath("$.error.displayType").value("LOG"))
                .andExpect(jsonPath("$.error.violations", hasSize(0)));
    }

    @Test
    @DisplayName("Feign 원격 오류는 원격 서비스의 상태·코드·메시지를 그대로 전달한다")
    void remoteException() throws Exception {
        mockMvc.perform(get("/test/remote"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("AUTH-404-01"))
                .andExpect(jsonPath("$.error.message").value("회원 정보를 찾을 수 없습니다."))
                .andExpect(jsonPath("$.error.displayType").value("TOAST"));
    }

    @Test
    @DisplayName("필수 파라미터 누락은 400 MISSING_PARAMETER와 violation으로 응답한다")
    void missingParameter() throws Exception {
        mockMvc.perform(get("/test/param"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value(CommonErrorCode.MISSING_PARAMETER.getCode()))
                .andExpect(jsonPath("$.error.violations[0].field").value("age"));
    }

    @Test
    @DisplayName("검색 조건 DTO: 타입 오류는 400 TYPE_MISMATCH 이고 자바 내부 문구를 내보내지 않는다. 필수 값 누락은 INVALID_INPUT_VALUE")
    void queryDto() throws Exception {
        mockMvc.perform(get("/test/query").param("age", "abc").param("from", "2026-99-99"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value(CommonErrorCode.TYPE_MISMATCH.getCode()))
                .andExpect(jsonPath("$.error.violations.length()").value(2))
                .andExpect(jsonPath("$.error.violations[*].field").value(Matchers.containsInAnyOrder("age", "from")))
                .andExpect(content().string(Matchers.not(Matchers.containsString("java."))));
        mockMvc.perform(get("/test/query"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value(CommonErrorCode.INVALID_INPUT_VALUE.getCode()))
                .andExpect(jsonPath("$.error.violations[0].field").value("age"));
        mockMvc.perform(get("/test/query").param("age", "3")).andExpect(status().isOk());
    }

    @Test
    @DisplayName("파라미터 타입 오류는 400 TYPE_MISMATCH로 응답한다")
    void typeMismatch() throws Exception {
        mockMvc.perform(get("/test/param").param("age", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value(CommonErrorCode.TYPE_MISMATCH.getCode()))
                .andExpect(jsonPath("$.error.violations[0].field").value("age"));
    }

    @Test
    @DisplayName("@Valid 본문 검증 실패는 400 INVALID_INPUT_VALUE와 필드별 violation으로 응답한다")
    void invalidBody() throws Exception {
        mockMvc.perform(post("/test/body")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nickname\":\"\",\"email\":\"not-email\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value(CommonErrorCode.INVALID_INPUT_VALUE.getCode()))
                .andExpect(jsonPath("$.error.violations[*].field", containsInAnyOrder("nickname", "email")));
    }

    @Test
    @DisplayName("읽을 수 없는 JSON 본문은 400 INVALID_JSON_FORMAT으로 응답한다")
    void malformedJson() throws Exception {
        mockMvc.perform(post("/test/body")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{nickname:"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value(CommonErrorCode.INVALID_JSON_FORMAT.getCode()));
    }

    @Test
    @DisplayName("지원하지 않는 HTTP 메서드는 405로 응답한다")
    void methodNotAllowed() throws Exception {
        mockMvc.perform(post("/test/param"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.error.code").value(CommonErrorCode.METHOD_NOT_ALLOWED.getCode()));
    }

    @Test
    @DisplayName("지원하지 않는 Content-Type은 415로 응답한다")
    void unsupportedMediaType() throws Exception {
        mockMvc.perform(post("/test/body")
                        .contentType(MediaType.TEXT_PLAIN)
                        .content("hello"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.error.code").value(CommonErrorCode.UNSUPPORTED_MEDIA_TYPE.getCode()));
    }

    @Test
    @DisplayName("multipart 요청에 필수 파일 항목이 없으면 400(COMMON-400-06)이고 항목 이름을 알려 준다")
    void missingRequestPart() throws Exception {
        mockMvc.perform(multipart("/test/upload").file(new MockMultipartFile("other", "a.jpg", "image/jpeg", new byte[]{1})))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value(CommonErrorCode.MISSING_PARAMETER.getCode()))
                .andExpect(jsonPath("$.error.violations[0].field").value("files"));
    }

    @Test
    @DisplayName("multipart 요청을 읽을 수 없으면 500이 아니라 400(COMMON-400-01)이다")
    void brokenMultipart() throws Exception {
        mockMvc.perform(get("/test/broken-multipart"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value(CommonErrorCode.INVALID_INPUT_VALUE.getCode()));
    }

    @Test
    @DisplayName("예상하지 못한 예외는 500 INTERNAL_SERVER_ERROR로 응답하고 내부 메시지를 노출하지 않는다")
    void unexpectedException() throws Exception {
        mockMvc.perform(get("/test/boom"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.error.code").value(CommonErrorCode.INTERNAL_SERVER_ERROR.getCode()))
                .andExpect(jsonPath("$.error.message").value(CommonErrorCode.INTERNAL_SERVER_ERROR.getMessage()));
    }
}
