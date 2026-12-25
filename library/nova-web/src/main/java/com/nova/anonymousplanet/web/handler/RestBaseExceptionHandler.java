package com.nova.anonymousplanet.web.handler;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.exc.ValueInstantiationException;
import com.nova.anonymousplanet.core.constant.error.CommonErrorCode;
import com.nova.anonymousplanet.core.constant.error.ErrorCode;
import com.nova.anonymousplanet.core.exception.NovaApplicationException;
import com.nova.anonymousplanet.core.exception.common.InvalidEnumCodeException;
import com.nova.anonymousplanet.core.model.response.NovaErrorResponse;
import com.nova.anonymousplanet.core.model.response.NovaErrorResponse.Violation;
import com.nova.anonymousplanet.core.model.response.NovaResponse;
import com.nova.anonymousplanet.web.i18n.ErrorMessageResolver;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.MessageSource;
import org.springframework.context.MessageSourceAware;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.web.handler
 * fileName : RestBaseExceptionHandler
 * author : Jinhong Min
 * date : 2026-02-27
 * description :
 * 서블릿(MVC) 서비스 공통 예외 처리. 각 서비스는 이 클래스를 상속한 @RestControllerAdvice를 둔다.
 * - 로그 형식: [코드 상수명] 로그 메시지 ... (exception=클래스명)
 * - 5xx는 ERROR + 스택 트레이스, 4xx는 WARN (스택 트레이스 없음)
 * - 사용자 메시지는 요청 언어에 맞게 고른다 ({@link ErrorMessageResolver}). 메시지 파일에 없으면 ErrorCode의 한국어 메시지
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-02-27      Jinhong Min      최초 생성
 * 2026-12-08      Jinhong Min      로그 형식 통일, 파라미터 검증/405/415/413/누락·타입 오류 핸들러 추가
 * ==============================================
 */
@Slf4j
public class RestBaseExceptionHandler implements MessageSourceAware {

    private ErrorMessageResolver messages = new ErrorMessageResolver(null);

    /**
     * 빈으로 등록되면 Spring이 messageSource를 넣어 준다. (직접 new로 만들면 한국어 기본 메시지만 쓴다)
     */
    @Override
    public void setMessageSource(MessageSource messageSource) {
        this.messages = new ErrorMessageResolver(messageSource);
    }

    // =========================================================
    // 1. 프로젝트 표준 예외
    // =========================================================

    /**
     * NovaApplicationException 계열 (서비스에서 직접 던진 예외, Feign 원격 오류 포함)
     */
    @ExceptionHandler(NovaApplicationException.class)
    public ResponseEntity<NovaResponse<Void>> handleNovaException(NovaApplicationException ex) {
        logNovaException(ex);
        NovaErrorResponse error = NovaErrorResponse.of(ex.getErrorCode(), userMessage(ex), ex.getDisplayType());
        return ResponseEntity
                .status(ex.getErrorCode().getStatus())
                .body(NovaResponse.fail(error));
    }

    // =========================================================
    // 2. 입력값 검증 (400)
    // =========================================================

    /**
     * @Valid @RequestBody 검증 실패
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<NovaResponse<Void>> handleMethodArgumentNotValid(MethodArgumentNotValidException ex) {
        // 검색 조건 DTO 의 값을 타입으로 바꾸지 못한 경우: 기본 문구에는 자바 클래스 이름이 들어 있어 그대로 내보내지 않는다
        List<FieldError> mismatches = ex.getBindingResult().getFieldErrors().stream().filter(FieldError::isBindingFailure).toList();
        if (!mismatches.isEmpty()) {
            String message = messages.text("violation.invalid-format", "형식이 올바르지 않습니다.");
            return respond(CommonErrorCode.TYPE_MISMATCH, mismatches.stream().map(error -> new Violation(error.getField(), message)).toList(), ex,
                    mismatches.getFirst().getField(), mismatches.getFirst().getRejectedValue());
        }
        return respond(CommonErrorCode.INVALID_INPUT_VALUE, ViolationConverter.from(ex.getBindingResult()), ex);
    }

    /**
     * @RequestParam/@PathVariable 등에 선언한 제약 검증 실패 (Spring 6.1+)
     */
    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<NovaResponse<Void>> handleHandlerMethodValidation(HandlerMethodValidationException ex) {
        return respond(CommonErrorCode.INVALID_INPUT_VALUE, ViolationConverter.from(ex), ex);
    }

    /**
     * @Validated 클래스의 메서드 파라미터 검증 실패
     */
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<NovaResponse<Void>> handleConstraintViolation(ConstraintViolationException ex) {
        return respond(CommonErrorCode.INVALID_INPUT_VALUE, ViolationConverter.from(ex.getConstraintViolations()), ex);
    }

    /**
     * 필수 쿼리 파라미터 누락
     */
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<NovaResponse<Void>> handleMissingParameter(MissingServletRequestParameterException ex) {
        return respond(CommonErrorCode.MISSING_PARAMETER, List.of(new Violation(ex.getParameterName(), messages.text("violation.required", "필수 값입니다."))), ex,
                ex.getParameterName());
    }

    /**
     * 필수 요청 헤더 누락
     */
    @ExceptionHandler(MissingRequestHeaderException.class)
    public ResponseEntity<NovaResponse<Void>> handleMissingHeader(MissingRequestHeaderException ex) {
        return respond(CommonErrorCode.MISSING_PARAMETER, List.of(new Violation(ex.getHeaderName(), messages.text("violation.required-header", "필수 헤더입니다."))), ex,
                ex.getHeaderName());
    }

    /**
     * 쿼리 파라미터/경로 변수 타입 변환 실패 (예: 숫자 자리에 문자)
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<NovaResponse<Void>> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
        return respond(CommonErrorCode.TYPE_MISMATCH, List.of(new Violation(ex.getName(), messages.text("violation.invalid-format", "형식이 올바르지 않습니다."))), ex,
                ex.getName(), ex.getValue());
    }

    /**
     * 요청 본문을 읽을 수 없음 (JSON 문법 오류, Enum 코드 오류 등)
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<NovaResponse<Void>> handleHttpMessageNotReadable(HttpMessageNotReadableException ex) {
        // Enum 역직렬화 중 던진 InvalidEnumCodeException이 Jackson 예외에 감싸진 경우: 필드명을 붙여 응답
        if (ex.getCause() instanceof ValueInstantiationException vie
                && vie.getCause() instanceof InvalidEnumCodeException iec) {
            String fieldName = extractLastFieldName(vie.getPath());
            iec.logContext("field", fieldName);
            logNovaException(iec);

            String message = userMessage(iec);
            NovaErrorResponse error = NovaErrorResponse.of(iec.getErrorCode(), message, iec.getDisplayType(),
                    List.of(new Violation(fieldName, message)));
            return ResponseEntity
                    .status(iec.getErrorCode().getStatus())
                    .body(NovaResponse.fail(error));
        }
        return respond(CommonErrorCode.INVALID_JSON_FORMAT, List.of(), ex);
    }

    // =========================================================
    // 3. 요청 경로/방식/형식 (404, 405, 413, 415)
    // =========================================================

    /**
     * 매핑되지 않은 경로 (spring.mvc.throw-exception-if-no-handler-found=true 인 경우)
     */
    @ExceptionHandler(NoHandlerFoundException.class)
    public ResponseEntity<NovaResponse<Void>> handleNoHandlerFound(NoHandlerFoundException ex) {
        return respond(CommonErrorCode.NOT_FOUND_ENDPOINT, List.of(), ex, ex.getHttpMethod(), ex.getRequestURL());
    }

    /**
     * 매핑되지 않은 경로 (Spring 6.1+ 기본 동작: 정적 리소스 핸들러에서 발생)
     */
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<NovaResponse<Void>> handleNoResourceFound(NoResourceFoundException ex) {
        return respond(CommonErrorCode.NOT_FOUND_ENDPOINT, List.of(), ex, ex.getHttpMethod(), ex.getResourcePath());
    }

    /**
     * 지원하지 않는 HTTP 메소드
     */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<NovaResponse<Void>> handleMethodNotSupported(HttpRequestMethodNotSupportedException ex) {
        return respond(CommonErrorCode.METHOD_NOT_ALLOWED, List.of(), ex, ex.getMethod());
    }

    /**
     * 지원하지 않는 Content-Type
     */
    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<NovaResponse<Void>> handleMediaTypeNotSupported(HttpMediaTypeNotSupportedException ex) {
        return respond(CommonErrorCode.UNSUPPORTED_MEDIA_TYPE, List.of(), ex, ex.getContentType());
    }

    /**
     * 업로드 크기 제한 초과
     */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<NovaResponse<Void>> handleMaxUploadSize(MaxUploadSizeExceededException ex) {
        return respond(CommonErrorCode.PAYLOAD_TOO_LARGE, List.of(), ex);
    }

    /**
     * multipart 요청의 필수 파일 항목(@RequestPart) 누락
     */
    @ExceptionHandler(MissingServletRequestPartException.class)
    public ResponseEntity<NovaResponse<Void>> handleMissingPart(MissingServletRequestPartException ex) {
        return respond(CommonErrorCode.MISSING_PARAMETER, List.of(new Violation(ex.getRequestPartName(), messages.text("violation.required", "필수 값입니다."))), ex,
                ex.getRequestPartName());
    }

    /**
     * multipart 요청을 읽을 수 없음 (multipart 가 아니거나 깨진 요청). 크기 초과는 위에서 따로 처리한다
     */
    @ExceptionHandler(MultipartException.class)
    public ResponseEntity<NovaResponse<Void>> handleMultipart(MultipartException ex) {
        return respond(CommonErrorCode.INVALID_INPUT_VALUE, List.of(), ex);
    }

    // =========================================================
    // 4. 그 외 예상치 못한 예외 (500)
    // =========================================================

    @ExceptionHandler(Exception.class)
    public ResponseEntity<NovaResponse<Void>> handleUnexpectedException(Exception ex) {
        return respond(CommonErrorCode.INTERNAL_SERVER_ERROR, List.of(), ex);
    }

    // =========================================================
    // 내부 헬퍼
    // =========================================================

    /**
     * Spring/Jakarta 예외를 ErrorCode 기반 표준 응답으로 변환하고 로그를 남긴다
     *
     * @param args ErrorCode 메시지 템플릿({})에 치환할 값
     */
    protected ResponseEntity<NovaResponse<Void>> respond(ErrorCode errorCode, List<Violation> violations, Throwable ex, Object... args) {
        String violationFields = violations.isEmpty() ? ""
                : " violations=" + violations.stream().map(Violation::field).toList();
        log(errorCode, errorCode.formatLogMessage(args) + violationFields, ex);

        NovaErrorResponse error = NovaErrorResponse.of(errorCode, messages.resolve(errorCode, args), errorCode.getDisplayType(), violations);
        return ResponseEntity
                .status(errorCode.getStatus())
                .body(NovaResponse.fail(error));
    }

    /**
     * 예외의 사용자 메시지: userMessage(...)로 직접 지정했으면 그 문구, 아니면 요청 언어의 ErrorCode 메시지
     */
    protected String userMessage(NovaApplicationException ex) {
        return ex.hasCustomUserMessage() ? ex.getUserMessage() : messages.resolve(ex.getErrorCode(), ex.getMessageArgs());
    }

    /**
     * NovaApplicationException 로그 (로그 메시지 + context)
     */
    protected void logNovaException(NovaApplicationException ex) {
        String context = ex.getLogContext().isEmpty() ? "" : " context=" + ex.getLogContext();
        log(ex.getErrorCode(), ex.getLogMessage() + context, ex);
    }

    /**
     * 표준 로그 형식: [코드 상수명] 로그 메시지 (exception=클래스명)
     * - 5xx: ERROR + 스택 트레이스 (서버 장애)
     * - 4xx: WARN, 스택 트레이스 없음 (클라이언트 요청 오류)
     */
    private void log(ErrorCode errorCode, String message, Throwable ex) {
        String line = String.format("[%s %s] %s (exception=%s)",
                errorCode.getCode(), errorCode.getName(), message, ex.getClass().getSimpleName());
        if (errorCode.getStatus().is5xxServerError()) {
            log.error(line, ex); // 마지막 인자로 예외를 넘겨야 스택 트레이스가 출력됨
        } else {
            log.warn(line);
        }
    }

    /**
     * Jackson의 Reference 경로에서 실제 필드명을 추출 (e.g., "data.gender" -> "gender")
     */
    private String extractLastFieldName(List<JacksonException.Reference> path) {
        if (path == null || path.isEmpty()) return "unknown";

        JacksonException.Reference lastReference = path.get(path.size() - 1);
        if (lastReference.getPropertyName() != null) {
            return lastReference.getPropertyName();
        }
        if (lastReference.getIndex() >= 0) {
            return String.valueOf(lastReference.getIndex());
        }
        return "unknown";
    }
}
