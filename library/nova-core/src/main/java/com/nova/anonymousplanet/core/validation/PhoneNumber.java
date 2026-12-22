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
 * fileName : PhoneNumber
 * author : Jinhong Min
 * date : 2026-12-22
 * description :
 * 휴대폰 번호 형식 검사: 숫자만, 010·011·016~019 로 시작하는 10~11자리 (RegexUtils.PHONE_REGEX)
 * - null 은 통과한다. 필수 여부는 @NotBlank 로 따로 검사한다
 * - 기본 문구: {violation.phoneNumber.format} (nova-core errors_<언어>.properties). message 로 바꿀 수 있다
 *
 * 사용 예: @NotBlank @PhoneNumber String phoneNumber
 * ===============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-22      Jinhong Min      최초 생성
 * ==============================================
 */
@Documented
@Constraint(validatedBy = {})
@Pattern(regexp = RegexUtils.PHONE_REGEX)
@ReportAsSingleViolation
@Target({FIELD, METHOD, PARAMETER, ANNOTATION_TYPE})
@Retention(RUNTIME)
public @interface PhoneNumber {

    String message() default "{violation.phoneNumber.format}";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
