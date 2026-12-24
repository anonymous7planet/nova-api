package com.nova.anonymousplanet.auth.exception.user;

import com.nova.anonymousplanet.auth.exception.AuthErrorCode;
import com.nova.anonymousplanet.core.exception.category.ConflictException;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.exception.user
 * fileName : AdminAccountLimitException
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 그 권한의 관리자 인원이 가득 참 (409, AUTH-409-08)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
public class AdminAccountLimitException extends ConflictException {

    public AdminAccountLimitException() {
        super(AuthErrorCode.ADMIN_ACCOUNT_LIMIT_EXCEEDED);
    }
}
