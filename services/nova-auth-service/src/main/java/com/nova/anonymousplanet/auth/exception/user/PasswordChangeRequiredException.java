package com.nova.anonymousplanet.auth.exception.user;

import com.nova.anonymousplanet.auth.exception.AuthErrorCode;
import com.nova.anonymousplanet.core.exception.category.ForbiddenException;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.exception.user
 * fileName : PasswordChangeRequiredException
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 초기 비밀번호를 바꿔야 로그인할 수 있음 (403, AUTH-403-05)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
public class PasswordChangeRequiredException extends ForbiddenException {

    public PasswordChangeRequiredException() {
        super(AuthErrorCode.PASSWORD_CHANGE_REQUIRED);
    }
}
