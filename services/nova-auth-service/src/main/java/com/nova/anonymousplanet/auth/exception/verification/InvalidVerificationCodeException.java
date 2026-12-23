package com.nova.anonymousplanet.auth.exception.verification;

import com.nova.anonymousplanet.auth.exception.AuthErrorCode;
import com.nova.anonymousplanet.core.exception.category.BadRequestException;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.exception.verification
 * fileName : InvalidVerificationCodeException
 * author : Jinhong Min
 * date : 2026-12-23
 * description : 인증번호가 틀림 (400, AUTH-400-04)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-23      Jinhong Min      최초 생성
 * ==============================================
 */
public class InvalidVerificationCodeException extends BadRequestException {

    public InvalidVerificationCodeException() {
        super(AuthErrorCode.VERIFICATION_CODE_INVALID);
    }
}
