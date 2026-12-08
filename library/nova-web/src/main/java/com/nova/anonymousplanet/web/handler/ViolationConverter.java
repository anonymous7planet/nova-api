package com.nova.anonymousplanet.web.handler;

import com.nova.anonymousplanet.core.model.response.NovaErrorResponse.Violation;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Path;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.validation.method.ParameterValidationResult;
import org.springframework.web.method.annotation.HandlerMethodValidationException;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.web.handler
 * fileName : ViolationConverter
 * author : Jinhong Min
 * date : 2026-12-08
 * description :
 * Spring/Jakarta 검증 결과를 NovaErrorResponse.Violation 목록으로 변환
 * - BindingResult: @Valid @RequestBody (필드 오류 + 객체 단위 오류 모두 포함)
 * - ConstraintViolation: @Validated 클래스의 메서드 파라미터 검증
 * - HandlerMethodValidationException: @RequestParam/@PathVariable 등에 붙인 제약 검증 (Spring 6.1+)
 * - 사용자가 입력한 값(rejectedValue)은 민감 정보 노출 위험이 있어 담지 않는다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-08      Jinhong Min      최초 생성
 * ==============================================
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class ViolationConverter {

    /**
     * BindingResult -> Violation 목록 (필드 오류 + 객체 단위 오류)
     */
    public static List<Violation> from(BindingResult bindingResult) {
        if (bindingResult == null) {
            return List.of();
        }
        List<Violation> violations = new ArrayList<>();
        bindingResult.getAllErrors().forEach(error -> {
            // FieldError면 필드명, 클래스 단위 검증(@AssertTrue 등) 오류면 객체명
            String field = (error instanceof FieldError fieldError) ? fieldError.getField() : error.getObjectName();
            violations.add(new Violation(field, error.getDefaultMessage()));
        });
        return violations;
    }

    /**
     * ConstraintViolation 목록 -> Violation 목록
     */
    public static List<Violation> from(Collection<? extends ConstraintViolation<?>> constraintViolations) {
        if (constraintViolations == null) {
            return List.of();
        }
        return constraintViolations.stream()
                .map(cv -> new Violation(lastNodeName(cv.getPropertyPath()), cv.getMessage()))
                .toList();
    }

    /**
     * HandlerMethodValidationException -> Violation 목록
     */
    public static List<Violation> from(HandlerMethodValidationException ex) {
        List<Violation> violations = new ArrayList<>();
        for (ParameterValidationResult result : ex.getParameterValidationResults()) {
            String paramName = result.getMethodParameter().getParameterName();
            for (MessageSourceResolvable error : result.getResolvableErrors()) {
                // @Valid 객체 파라미터의 필드 오류는 필드명을, 그 외에는 파라미터명을 사용
                String field = (error instanceof FieldError fieldError) ? fieldError.getField() : paramName;
                violations.add(new Violation(field, error.getDefaultMessage()));
            }
        }
        return violations;
    }

    /**
     * 프로퍼티 경로의 마지막 노드명 (예: "signup.request.email" -> "email")
     */
    private static String lastNodeName(Path path) {
        String name = null;
        for (Path.Node node : path) {
            if (node.getName() != null) {
                name = node.getName();
            }
        }
        return name != null ? name : path.toString();
    }
}
