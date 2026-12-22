package com.nova.anonymousplanet.auth.exception.user;

import com.nova.anonymousplanet.auth.exception.AuthErrorCode;
import com.nova.anonymousplanet.core.exception.NovaApplicationException;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.exception.user
 * fileName : UserWithdrawnException
 * author : Jinhong Min
 * date : 2026-12-22
 * description : 탈퇴한 회원 (410, AUTH-410-01). 비밀번호가 맞을 때만 알려 준다 (가입 여부를 숨기기 위해)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-22      Jinhong Min      최초 생성
 * ==============================================
 */
public class UserWithdrawnException extends NovaApplicationException {

    public UserWithdrawnException() {
        super(AuthErrorCode.USER_WITHDRAWN);
    }
}
