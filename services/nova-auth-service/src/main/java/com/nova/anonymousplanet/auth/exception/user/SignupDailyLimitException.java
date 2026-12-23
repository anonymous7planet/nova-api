package com.nova.anonymousplanet.auth.exception.user;

import com.nova.anonymousplanet.auth.exception.AuthErrorCode;
import com.nova.anonymousplanet.core.exception.category.ConflictException;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.exception.user
 * fileName : SignupDailyLimitException
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 오늘 가입자 수가 참 (409, AUTH-409-06)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
public class SignupDailyLimitException extends ConflictException {

    public SignupDailyLimitException() {
        super(AuthErrorCode.SIGNUP_DAILY_LIMIT_EXCEEDED);
    }
}
