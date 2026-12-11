package com.nova.anonymousplanet.core.exception;

import com.nova.anonymousplanet.core.constant.DisplayTypeCode;
import com.nova.anonymousplanet.core.constant.error.ErrorCode;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.IntPredicate;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.core.exception
 * fileName : NovaApplicationException
 * author : Jinhong Min
 * date : 2026-02-13
 * description :
 * [Project Nova - 최상위 예외]
 * 계층 구조
 * - NovaApplicationException (최상위)
 *   ├─ BadRequestException(400) / UnauthorizedException(401) / ForbiddenException(403)
 *   │  NotFoundException(404) / ConflictException(409) / ServerException(500)  : HTTP 상태별 분류 (category 패키지)
 *   │    └─ 자주 쓰는 상세 예외 (예: InvalidEnumCodeException, UserNotFoundException)
 *   └─ RemoteServiceException : 다른 서비스(Feign) 오류 전달 (상태 가변)
 *
 * 메시지 규칙
 * - messageArgs(...)  : ErrorCode 메시지 템플릿의 {}를 채운다 (사용자 메시지·로그 메시지 공통, 같은 순서)
 * - logContext(k, v)  : 로그에만 남길 부가 정보 (응답에는 나가지 않음, 로그에 context={...}로 출력)
 * - userMessage(...)  : 사용자 메시지를 ErrorCode 기본값 대신 지정 (드물게 사용)
 *
 * 주의 사항
 * - logContext에는 개인정보·민감정보(이메일, 전화번호, 비밀번호, 토큰, 주민번호 등)를 넣지 않는다.
 *   회원 식별이 필요하면 userId/uuid 같은 내부 식별자만 사용한다.
 * - 분류 클래스(NotFoundException 등)와 ErrorCode의 HTTP 상태가 다르면 WARN 로그를 남긴다 (예외는 던지지 않음).
 * - 실제 HTTP 상태와 로그 레벨은 클래스가 아니라 ErrorCode.status가 결정한다
 *
 * 사용 예
 * throw new NotFoundException(SystemErrorCode.CODE_NOT_FOUND).messageArgs(codeId);
 * throw new UserNotFoundException().logContext("userId", userId).logContext("reason", "토큰 재발급 대상");
 * throw new ServerException(CommonErrorCode.DATABASE_ERROR, e);
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-02-13      Jinhong Min      최초 생성
 * 2026-12-08      Jinhong Min      생성자 단순화, 플루언트 API(messageArgs/logContext/userMessage) 도입, customMessage 제거
 * ==============================================
 */
public abstract class NovaApplicationException extends RuntimeException {

    private static final Logger log = LoggerFactory.getLogger(NovaApplicationException.class);
    private static final Object[] NO_ARGS = new Object[0];
    private static final Set<String> WARNED_MISMATCHES = ConcurrentHashMap.newKeySet(); // 같은 불일치는 한 번만 경고

    private final ErrorCode errorCode;
    private final Map<String, Object> logContext = new LinkedHashMap<>(); // 로그 전용 부가 정보 (입력 순서 유지)
    private Object[] messageArgs = NO_ARGS; // 메시지 템플릿 {} 치환 값
    private String userMessage;             // 사용자 메시지 대체 (선택, 기본은 ErrorCode.message)

    protected NovaApplicationException(ErrorCode errorCode) {
        this(errorCode, null);
    }

    protected NovaApplicationException(ErrorCode errorCode, Throwable cause) {
        super(null, cause); // 메시지는 getMessage()에서 지연 생성 (messageArgs 반영)
        this.errorCode = Objects.requireNonNull(errorCode, "errorCode must not be null");
    }

    /**
     * 분류 클래스가 기대하는 HTTP 상태와 ErrorCode의 상태가 맞는지 확인하고, 다르면 WARN 로그를 남긴다.
     * 예외 처리 중 또 다른 예외로 원래 오류가 묻히지 않도록 예외는 던지지 않는다.
     *
     * @param expected        기대 상태 판별 (예: status -> status == 404)
     * @param expectedLabel   로그에 표시할 기대 상태 (예: "404")
     * @return 상태 일치 여부
     */
    protected final boolean verifyStatus(IntPredicate expected, String expectedLabel) {
        int actual = errorCode.getStatus().value();
        if (expected.test(actual)) {
            return true;
        }
        String key = getClass().getName() + "|" + errorCode.getCode();
        if (WARNED_MISMATCHES.add(key)) {
            log.warn("[ErrorCode 상태 불일치] {}은(는) {} 상태용인데 {}({})가 사용됨 - 응답은 ErrorCode 기준 {}로 나갑니다",
                    getClass().getSimpleName(), expectedLabel, errorCode.getCode(), errorCode.getName(), actual);
        }
        return false;
    }

    // ------------------------------------------------------------------
    // 플루언트 설정 (throw 직전에 체이닝)
    // ------------------------------------------------------------------

    /**
     * ErrorCode 메시지 템플릿의 {}에 채울 값 (사용자 메시지, 로그 메시지 공통, 같은 순서)
     */
    public NovaApplicationException messageArgs(Object... args) {
        this.messageArgs = (args == null) ? NO_ARGS : args.clone();
        return this;
    }

    /**
     * 사용자 메시지를 ErrorCode 기본값 대신 지정 (드물게 사용, {} 치환은 동일하게 적용)
     */
    public NovaApplicationException userMessage(String userMessage) {
        this.userMessage = userMessage;
        return this;
    }

    /**
     * 로그에만 남길 부가 정보 추가 (응답에는 포함되지 않음, 로그에 context={...}로 출력)
     */
    public NovaApplicationException logContext(String key, Object value) {
        this.logContext.put(key, value);
        return this;
    }

    // ------------------------------------------------------------------
    // 조회
    // ------------------------------------------------------------------

    public ErrorCode getErrorCode() {
        return errorCode;
    }

    public DisplayTypeCode getDisplayType() {
        return errorCode.getDisplayType();
    }

    /**
     * 클라이언트에 전달할 사용자 메시지 (messageArgs 치환 적용)
     */
    public String getUserMessage() {
        return (userMessage != null) ? ErrorCode.format(userMessage, messageArgs) : errorCode.formatMessage(messageArgs);
    }

    /**
     * 로그 메시지: ErrorCode.logMessage (messageArgs 치환)
     */
    public String getLogMessage() {
        return errorCode.formatLogMessage(messageArgs);
    }

    public Map<String, Object> getLogContext() {
        return Collections.unmodifiableMap(logContext);
    }

    /**
     * userMessage(...)로 사용자 메시지를 직접 지정했는지 여부.
     * 지정했다면 다국어 메시지 파일 대신 그 문구를 그대로 쓴다.
     */
    public boolean hasCustomUserMessage() {
        return userMessage != null;
    }

    public Object[] getMessageArgs() {
        return messageArgs.clone();
    }

    /**
     * Throwable 메시지: [코드] 로그 메시지 (스택 트레이스만 보고도 코드 식별 가능)
     */
    @Override
    public String getMessage() {
        return "[" + errorCode.getCode() + "] " + getLogMessage();
    }
}
