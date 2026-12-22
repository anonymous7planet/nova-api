package com.nova.anonymousplanet.core.model.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.nova.anonymousplanet.core.constant.LogContextCode;
import org.slf4j.MDC;

import java.io.Serializable;
import java.time.LocalDateTime;


// 페이징 응답은 NovaResponse<NovaPagingResponse<T>> 형태로 사용

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.core.model.response
 * fileName : NovaResponse
 * author : Jinhong Min
 * date : 2026-02-27
 * description :
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-02-27      Jinhong Min      최초 생성
 * 2026-12-08      Jinhong Min      null 필드는 {} 대신 null로 응답, 추적 정보 주입을 팩토리로 이동, requestId -> spanId
 * ==============================================
 */
public record NovaResponse<T>(
        @JsonProperty("success") // JSON 응답에서는 success로 보이게 강제
        boolean isSuccess,
        String message,
        T data,                     // 데이터가 없으면 null (키는 항상 존재)
        String traceId,             // 요청 전체 추적 ID (gateway에서 생성되어 모든 서비스에 전파)
        String spanId,              // 서비스(구간)별 요청 ID (각 서비스 진입 시 새로 생성)
        String path,
        NovaErrorResponse error,    // 성공 시 null
        LocalDateTime timestamp
) implements Serializable {

    /*
     * 추적 정보(traceId, spanId, path)와 timestamp는 생성자가 아닌 팩토리 메서드에서 주입한다.
     * compact constructor에서 주입하면 Feign 등으로 역직렬화할 때도 실행되어
     * 원본 timestamp가 덮어써지고 현재 서비스의 MDC 값이 섞이기 때문이다.
     */

    // --- [성공 응답 팩토리 메서드] ---
    /**
     * 데이터와 메시지를 포함한 성공 응답
     */
    public static <T> NovaResponse<T> success(T data, String message) {
        return new NovaResponse<>(true, message, data, mdc(LogContextCode.TRACE_ID), mdc(LogContextCode.SPAN_ID),
                mdc(LogContextCode.REQUEST_PATH), null, LocalDateTime.now());
    }

    /**
     * 데이터만 포함한 성공 응답 (기본 메시지 사용)
     */
    public static <T> NovaResponse<T> success(T data) {
        return success(data, "성공");
    }

    /**
     * 데이터 없이 메시지만 포함한 성공 응답
     */
    public static NovaResponse<Void> success(String message) {
        return success(null, message);
    }

    public static NovaResponse<Void> success() {
        return success(null, "성공");
    }

    // --- [실패 응답 팩토리 메서드] ---

    /**
     * 에러 정보를 포함한 실패 응답 (추적 정보는 MDC에서 주입)
     */
    public static NovaResponse<Void> fail(NovaErrorResponse error) {
        return fail("실패", error);
    }

    /**
     * 에러 정보와 커스텀 메시지를 포함한 실패 응답 (추적 정보는 MDC에서 주입)
     */
    public static NovaResponse<Void> fail(String message, NovaErrorResponse error) {
        return fail(message, mdc(LogContextCode.TRACE_ID), mdc(LogContextCode.SPAN_ID), mdc(LogContextCode.REQUEST_PATH), error);
    }

    /**
     * 추적 정보를 직접 지정하는 실패 응답 (MDC를 쓸 수 없는 WebFlux Gateway 등에서 사용)
     */
    public static NovaResponse<Void> fail(String message, String traceId, String spanId, String path, NovaErrorResponse error) {
        return new NovaResponse<>(false, message, null, traceId, spanId, path, error, LocalDateTime.now());
    }

    private static String mdc(LogContextCode code) {
        return MDC.get(code.getMdcKey());
    }
}
