package com.nova.anonymousplanet.core.validation;

import com.nova.anonymousplanet.core.constant.YesNoCode;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

/**
 * ==============================================
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.core.validation
 * fileName : AgreedYesValidator
 * author : Jinhong Min
 * date : 2026-12-22
 * description :
 * @AgreedYes 검사 구현: null 이거나 YES 면 통과
 * ===============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-22      Jinhong Min      최초 생성
 * ==============================================
 */
public class AgreedYesValidator implements ConstraintValidator<AgreedYes, YesNoCode> {

    @Override
    public boolean isValid(YesNoCode value, ConstraintValidatorContext context) {
        return value == null || value == YesNoCode.YES;
    }
}
