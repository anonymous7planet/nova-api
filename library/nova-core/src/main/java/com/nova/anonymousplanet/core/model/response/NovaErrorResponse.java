package com.nova.anonymousplanet.core.model.response;

import com.nova.anonymousplanet.core.constant.DisplayTypeCode;
import com.nova.anonymousplanet.core.constant.error.ErrorCode;

import java.io.Serializable;
import java.util.List;
import java.util.Objects;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.core.model.response
 * fileName : NovaErrorResponse
 * author : Jinhong Min
 * date : 2026-02-27
 * description :
 * NovaResponse.error에 담기는 에러 상세 정보
 * - code: ErrorCode.getCode() (예: AUTH-404-01)
 * - message: 사용자 노출 메시지 (args 치환이 끝난 최종 문자열)
 * - violations: 입력값 검증 실패 목록 (없으면 빈 리스트)
 * - Spring의 BindingResult / ConstraintViolation 변환은 nova-web(ViolationConverter)에서 담당한다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-02-27      Jinhong Min      최초 생성
 * 2026-12-08      Jinhong Min      rejectedValue 제거, validationErrors -> violations, BindingResult 의존 제거, 팩토리 정리
 * ==============================================
 */
public record NovaErrorResponse(
        String code,                    // 에러 코드 (예: AUTH-404-01)
        String message,                 // 사용자 노출 메시지
        DisplayTypeCode displayType,    // UI 노출 전략
        List<Violation> violations      // 입력값 검증 실패 목록 (없으면 [])
) implements Serializable {

    /**
     * Compact Constructor: violations를 null이 아닌 불변 리스트로 정규화
     */
    public NovaErrorResponse {
        violations = (violations == null) ? List.of() : List.copyOf(violations);
    }

    /**
     * ErrorCode의 기본 메시지/노출 전략 사용
     */
    public static NovaErrorResponse of(ErrorCode errorCode) {
        return of(errorCode, errorCode.getMessage(), errorCode.getDisplayType(), List.of());
    }

    /**
     * 사용자 메시지 지정 (예: args 치환된 메시지)
     */
    public static NovaErrorResponse of(ErrorCode errorCode, String message) {
        return of(errorCode, message, errorCode.getDisplayType(), List.of());
    }

    /**
     * 사용자 메시지와 노출 전략 지정
     */
    public static NovaErrorResponse of(ErrorCode errorCode, String message, DisplayTypeCode displayType) {
        return of(errorCode, message, displayType, List.of());
    }

    /**
     * 입력값 검증 실패 목록 포함 (메시지/노출 전략은 ErrorCode 기본값)
     */
    public static NovaErrorResponse of(ErrorCode errorCode, List<Violation> violations) {
        return of(errorCode, errorCode.getMessage(), errorCode.getDisplayType(), violations);
    }

    /**
     * 모든 값 지정 (null인 message/displayType은 ErrorCode 기본값 사용)
     */
    public static NovaErrorResponse of(ErrorCode errorCode, String message, DisplayTypeCode displayType, List<Violation> violations) {
        Objects.requireNonNull(errorCode, "errorCode must not be null");
        return new NovaErrorResponse(
                errorCode.getCode(),
                message != null ? message : errorCode.getMessage(),
                displayType != null ? displayType : errorCode.getDisplayType(),
                violations
        );
    }

    /**
     * 입력값 검증 실패 상세
     * - 사용자가 입력한 값(rejectedValue)은 비밀번호 등 민감 정보 노출 위험이 있어 응답에 포함하지 않는다
     */
    public record Violation(
            String field,       // 에러 발생 필드명 (객체 단위 검증 오류는 객체명)
            String message      // 필드별 에러 메시지
    ) implements Serializable {
    }
}
