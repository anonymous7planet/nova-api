package com.nova.anonymousplanet.auth.exception.user;

import com.nova.anonymousplanet.auth.exception.AuthErrorCode;
import com.nova.anonymousplanet.core.exception.category.ConflictException;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.exception.user
 * fileName : SignupQuotaFullException
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 가입 정원이 참 (409, AUTH-409-05)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
public class SignupQuotaFullException extends ConflictException {

    public SignupQuotaFullException() {
        super(AuthErrorCode.SIGNUP_QUOTA_FULL);
    }
}
