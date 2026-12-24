package com.nova.anonymousplanet.auth.exception.user;

import com.nova.anonymousplanet.auth.exception.AuthErrorCode;
import com.nova.anonymousplanet.core.exception.category.ForbiddenException;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.exception.user
 * fileName : UserSuspendedException
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 이용이 정지된 회원 (403, AUTH-403-04). 비밀번호가 맞은 일반 회원에게만 알려 준다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
public class UserSuspendedException extends ForbiddenException {

    public UserSuspendedException() {
        super(AuthErrorCode.USER_SUSPENDED);
    }
}
