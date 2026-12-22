package com.nova.anonymousplanet.core.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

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
 * fileName : AgreedYes
 * author : Jinhong Min
 * date : 2026-12-22
 * description :
 * 필수 동의 항목 검사: YesNoCode 값이 YES(Y)여야 한다. NO(N)이면 위반이다
 * - null 은 통과한다. 선택했는지는 @NotNull 로 따로 검사한다 (문구가 겹치지 않도록)
 * - 기본 문구: {violation.must-agree} (nova-core errors_<언어>.properties). 항목별 문구는 message 로 준다
 *
 * 사용 예: @NotNull @AgreedYes(message = "{violation.isTermsAgreed.must-agree}") YesNoCode isTermsAgreed
 * ===============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-22      Jinhong Min      최초 생성
 * ==============================================
 */
@Documented
@Constraint(validatedBy = AgreedYesValidator.class)
@Target({FIELD, METHOD, PARAMETER, ANNOTATION_TYPE})
@Retention(RUNTIME)
public @interface AgreedYes {

    String message() default "{violation.must-agree}";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
