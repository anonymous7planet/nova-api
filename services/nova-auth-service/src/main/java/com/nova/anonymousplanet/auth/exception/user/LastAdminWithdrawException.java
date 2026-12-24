package com.nova.anonymousplanet.auth.exception.user;

import com.nova.anonymousplanet.auth.exception.AuthErrorCode;
import com.nova.anonymousplanet.core.exception.category.ConflictException;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.exception.user
 * fileName : LastAdminWithdrawException
 * author : Jinhong Min
 * date : 2026-12-22
 * description : 로그인할 수 있는 마지막 최고관리자는 탈퇴·삭제·사용 중지·권한 변경할 수 없음 (409, AUTH-409-04)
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
