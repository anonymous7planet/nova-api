package com.nova.anonymousplanet.auth.exception.user;

import com.nova.anonymousplanet.auth.exception.AuthErrorCode;
import com.nova.anonymousplanet.core.exception.category.ConflictException;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.exception.user
 * fileName : DuplicatePhoneNumberException
 * author : Jinhong Min
 * date : 2026-12-22
 * description : 휴대폰 번호 중복 (409, AUTH-409-02)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-22      Jinhong Min      최초 생성
 * ==============================================
 */
public class DuplicatePhoneNumberException extends ConflictException {

    public DuplicatePhoneNumberException() {
        super(AuthErrorCode.PHONE_ALREADY_EXISTS);
    }
}
