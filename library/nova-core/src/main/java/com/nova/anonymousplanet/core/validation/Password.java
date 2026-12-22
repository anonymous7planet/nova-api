package com.nova.anonymousplanet.core.validation;

import com.nova.anonymousplanet.core.util.RegexUtils;
import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import jakarta.validation.ReportAsSingleViolation;
import jakarta.validation.constraints.Pattern;

import java.lang.annotation.Documented;
import java.lang.annotation.Retention;
import java.lang.annotation.Target;

import static java.lang.annotation.ElementType.ANNOTATION_TYPE;
import static java.lang.annotation.ElementType.FIELD;
import static java.lang.annotation.ElementType.METHOD;
import static java.lang.annotation.ElementType.PARAMETER;
import static java.lang.annotation.RetentionPolicy.RUNTIME;

/**
 * ==============================================
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.core.validation
 * fileName : Password
 * author : Jinhong Min
 * date : 2026-12-22
 * description :
 * 비밀번호 규칙 검사: 8~25자, 영문 대문자·소문자·숫자·특수문자(!@#$%^&*)를 각각 포함 (RegexUtils.PASSWORD_REGEX)
 * - null 은 통과한다. 필수 여부는 @NotBlank 로 따로 검사한다
 * - 기본 문구: {violation.password.format} (nova-core errors_<언어>.properties). message 로 바꿀 수 있다
 *
 * 사용 예: @NotBlank @Password String password
 * ===============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-22      Jinhong Min      최초 생성
 * ==============================================
 */
@Documented
@Constraint(validatedBy = {})
@Pattern(regexp = RegexUtils.PASSWORD_REGEX)
@ReportAsSingleViolation
@Target({FIELD, METHOD, PARAMETER, ANNOTATION_TYPE})
@Retention(RUNTIME)
public @interface Password {

    String message() default "{violation.password.format}";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
