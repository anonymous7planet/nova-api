package com.nova.anonymousplanet.sample.region;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** 시·도와 구·군이 {@link Regions} 목록에 있는지 검사한다. 비어 있는 값은 통과하므로 필수 여부는 {@code @NotBlank} 를 함께 붙인다 */
@Documented
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = ValidRegion.Validator.class)
public @interface ValidRegion {

    String message() default "{violation.region.invalid}";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    class Validator implements ConstraintValidator<ValidRegion, RegionPair> {

        @Override
        public boolean isValid(RegionPair value, ConstraintValidatorContext context) {
            if (value == null || value.city() == null || value.city().isBlank()
                    || value.district() == null || value.district().isBlank()
                    || Regions.contains(value.city(), value.district())) {
                return true;
            }
            context.disableDefaultConstraintViolation();
            context.buildConstraintViolationWithTemplate(context.getDefaultConstraintMessageTemplate())
                    .addPropertyNode("district").addConstraintViolation();
            return false;
        }
    }
}
