package com.nova.anonymousplanet.auth.exception.verification;

import com.nova.anonymousplanet.auth.exception.AuthErrorCode;
import com.nova.anonymousplanet.core.exception.category.BadRequestException;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.exception.verification
 * fileName : EmailNotVerifiedException
 * author : Jinhong Min
 * date : 2026-12-23
 * description : 이메일 인증을 마치지 않고 가입함 (400, AUTH-400-10)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-23      Jinhong Min      최초 생성
 * ==============================================
 */
public class EmailNotVerifiedException extends BadRequestException {

    public EmailNotVerifiedException() {
        super(AuthErrorCode.EMAIL_NOT_VERIFIED);
    }
}
