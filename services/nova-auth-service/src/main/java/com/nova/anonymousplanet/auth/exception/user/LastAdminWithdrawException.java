package com.nova.anonymousplanet.auth.exception.user;

import com.nova.anonymousplanet.auth.exception.AuthErrorCode;
import com.nova.anonymousplanet.core.exception.category.ConflictException;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.exception.user
 * fileName : LastAdminWithdrawException
 * author : Jinhong Min
 * date : 2026-12-22
 * description : 마지막 남은 관리자(ADMIN)는 탈퇴할 수 없음 (409, AUTH-409-04)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-22      Jinhong Min      최초 생성
 * ==============================================
 */
public class LastAdminWithdrawException extends ConflictException {

    public LastAdminWithdrawException() {
        super(AuthErrorCode.LAST_ADMIN_WITHDRAW);
    }
}
