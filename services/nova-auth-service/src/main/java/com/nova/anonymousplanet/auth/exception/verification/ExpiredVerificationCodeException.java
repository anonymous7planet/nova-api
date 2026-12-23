package com.nova.anonymousplanet.auth.exception.verification;

import com.nova.anonymousplanet.auth.exception.AuthErrorCode;
import com.nova.anonymousplanet.core.exception.category.BadRequestException;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.exception.verification
 * fileName : ExpiredVerificationCodeException
 * author : Jinhong Min
 * date : 2026-12-23
 * description : 인증번호가 없거나 만료됨, 이미 썼거나 입력 횟수를 넘김 (400, AUTH-400-05)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-23      Jinhong Min      최초 생성
 * ==============================================
 */
public class ExpiredVerificationCodeException extends BadRequestException {

    public ExpiredVerificationCodeException() {
        super(AuthErrorCode.VERIFICATION_CODE_EXPIRED);
    }
}
