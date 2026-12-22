package com.nova.anonymousplanet.auth.exception.user;

import com.nova.anonymousplanet.auth.exception.AuthErrorCode;
import com.nova.anonymousplanet.core.exception.category.BadRequestException;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.exception.user
 * fileName : CurrentPasswordMismatchException
 * author : Jinhong Min
 * date : 2026-12-22
 * description : 비밀번호 변경 때 지금 비밀번호가 틀림 (400, AUTH-400-06)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-22      Jinhong Min      최초 생성
 * ==============================================
 */
public class CurrentPasswordMismatchException extends BadRequestException {

    public CurrentPasswordMismatchException() {
        super(AuthErrorCode.CURRENT_PASSWORD_MISMATCH);
    }
}
