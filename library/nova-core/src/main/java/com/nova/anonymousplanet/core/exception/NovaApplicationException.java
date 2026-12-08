package com.nova.anonymousplanet.core.exception;

import com.nova.anonymousplanet.core.constant.DisplayTypeCode;
import com.nova.anonymousplanet.core.constant.error.ErrorCode;
import lombok.AccessLevel;
import lombok.Getter;

import java.util.HashMap;
import java.util.Map;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.core.exception
 * fileName : NovaException
 * author : Jinhong Min
 * date : 2026-02-13
 * description :
 * [Project Nova - 1st Depth]
 * 최상위 추상 예외 클래스입니다.
 *
 * [메시지 규칙]
 * - 사용자 메시지: ErrorCode.message 템플릿 (errorCustomMessage로 대체 가능)
 * - 로그 메시지: ErrorCode.logMessage 템플릿 + (선택) 상세 메시지
 * - 두 템플릿의 {}는 args(...)로 넘긴 값으로 같은 순서로 치환된다
 * - 동적 부가 정보는 addContext(key, value)로 남긴다
 *
 * [사용 예]
 * throw new UserNotFoundException();                                  // 기본 로그 메시지
 * throw new UserNotFoundException().addContext("userId", userId);     // 부가 정보
 * throw new CodeNotFoundException().args(codeId);                     // 템플릿 {} 치환
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-02-13      Jinhong Min      최초 생성
 * 2026-12-08      Jinhong Min      ErrorCode.logMessage 기본 사용, args() 템플릿 치환, getMessage() [코드] 형식
 * ==============================================
 */
@Getter
public abstract class NovaApplicationException extends RuntimeException {

    private static final Object[] NO_ARGS = new Object[0];

    private final ErrorCode errorCode;
    @Getter(AccessLevel.NONE)
    private final String errorCustomMessage;    // 사용자용 메시지 템플릿 (기본: ErrorCode.message) - UI 전략에 따라 노출
    private final DisplayTypeCode displayType;  // UI 전략: ALERT, TOAST, PAGE 등
    private final String customMessage;         // NovaResponse.message에 들어갈 메시지
    @Getter(AccessLevel.NONE)
    private final String logDetail;             // 개발자용: ErrorCode.logMessage 뒤에 덧붙일 상세 내용 (선택)
    private final Map<String, Object> context;  // 운영용: 필요 시 에러 시점 데이터 보관
    @Getter(AccessLevel.NONE)
    private Object[] args = NO_ARGS;            // 메시지 템플릿 {} 치환 값


    // --- 1. 가장 기본: ErrorCode 정보만 사용 ---
    protected NovaApplicationException(ErrorCode errorCode) {
        this(errorCode, (String) null);
    }

    // --- 2. 로그 상세 메시지 추가 (ErrorCode.logMessage 뒤에 덧붙음) ---
    protected NovaApplicationException(ErrorCode errorCode, String logDetail) {
        this(errorCode, null, logDetail);
    }

    // --- 3. NovaResponse 메시지와 로그 상세 메시지 커스텀 ---
    protected NovaApplicationException(ErrorCode errorCode, String customMessage, String logDetail) {
        this(errorCode, errorCode.getMessage(), customMessage, logDetail);
    }

    // --- 4. 사용자 메시지까지 모두 커스텀 ---
    protected NovaApplicationException(ErrorCode errorCode, String errorCustomMessage, String customMessage, String logDetail) {
        this(errorCode, errorCustomMessage, errorCode.getDisplayType(), customMessage, logDetail);
    }

    // --- 5. UI 전략(DisplayType)까지 커스텀 ---
    protected NovaApplicationException(ErrorCode errorCode, String errorCustomMessage, DisplayTypeCode displayType, String customMessage, String logDetail) {
        this(errorCode, errorCustomMessage, displayType, customMessage, logDetail, null);
    }

    // --- 6. 예외 연쇄(Cause) 포함 ---
    protected NovaApplicationException(ErrorCode errorCode, Throwable cause) {
        this(errorCode, errorCode.getMessage(), errorCode.getDisplayType(), null, null, cause);
    }

    // --- 7. 최상위 생성자 (모든 필드 초기화) ---
    protected NovaApplicationException(ErrorCode errorCode, String errorCustomMessage,
                                       DisplayTypeCode displayType, String customMessage,
                                       String logDetail, Throwable cause) {
        super(null, cause); // 메시지는 getMessage()에서 지연 생성 (args 반영)
        this.errorCode = errorCode;
        this.errorCustomMessage = errorCustomMessage != null ? errorCustomMessage : (errorCode != null ? errorCode.getMessage() : "");
        this.displayType = displayType != null ? displayType : (errorCode != null ? errorCode.getDisplayType() : DisplayTypeCode.NONE);
        this.customMessage = customMessage != null ? customMessage : "실패";
        this.logDetail = logDetail;
        this.context = new HashMap<>();
    }

    /**
     * 메시지 템플릿({})에 치환할 값 지정 (사용자 메시지, 로그 메시지 공통, 같은 순서)
     */
    public NovaApplicationException args(Object... args) {
        this.args = (args == null) ? NO_ARGS : args.clone();
        return this;
    }

    /**
     * 컨텍스트 데이터 추가 (선택적 사용)
     */
    public NovaApplicationException addContext(String key, Object value) {
        this.context.put(key, value);
        return this;
    }

    /**
     * 클라이언트에 전달할 사용자 메시지 (args 치환 적용)
     */
    public String getErrorCustomMessage() {
        return ErrorCode.format(errorCustomMessage, args);
    }

    /**
     * 로그용 메시지: ErrorCode.logMessage(args 치환) + 상세 메시지
     */
    public String getLogMessage() {
        String base = (errorCode != null) ? errorCode.formatLogMessage(args) : null;
        if (logDetail == null || logDetail.isBlank()) {
            return base != null ? base : "";
        }
        return (base == null || base.isBlank()) ? logDetail : base + " - " + logDetail;
    }

    /**
     * Throwable 메시지: [코드] 로그 메시지 (스택 트레이스만 보고도 코드 식별 가능)
     */
    @Override
    public String getMessage() {
        String code = (errorCode != null) ? errorCode.getCode() : "UNKNOWN";
        return "[" + code + "] " + getLogMessage();
    }

    public Object[] getArgs() {
        return args.clone();
    }
}
