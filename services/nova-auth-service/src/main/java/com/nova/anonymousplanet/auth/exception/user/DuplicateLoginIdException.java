package com.nova.anonymousplanet.auth.exception.user;

import com.nova.anonymousplanet.auth.exception.AuthErrorCode;
import com.nova.anonymousplanet.core.exception.category.ConflictException;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.exception.user
 * fileName : DuplicateLoginIdException
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 이미 쓰는 관리자 아이디 (409, AUTH-409-07)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
public class DuplicateLoginIdException extends ConflictException {

    public DuplicateLoginIdException() {
        super(AuthErrorCode.DUPLICATE_LOGIN_ID);
    }
}
