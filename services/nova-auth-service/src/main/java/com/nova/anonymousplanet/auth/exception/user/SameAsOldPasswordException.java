package com.nova.anonymousplanet.auth.exception.user;

import com.nova.anonymousplanet.auth.exception.AuthErrorCode;
import com.nova.anonymousplanet.core.exception.category.BadRequestException;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.exception.user
 * fileName : SameAsOldPasswordException
 * author : Jinhong Min
 * date : 2026-12-22
 * description : 새 비밀번호가 지금 비밀번호와 같음 (400, AUTH-400-07)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-22      Jinhong Min      최초 생성
 * ==============================================
 */
public class SameAsOldPasswordException extends BadRequestException {

    public SameAsOldPasswordException() {
        super(AuthErrorCode.SAME_AS_OLD_PASSWORD);
    }
}
