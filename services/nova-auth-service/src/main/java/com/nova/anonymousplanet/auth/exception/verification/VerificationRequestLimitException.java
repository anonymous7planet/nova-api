package com.nova.anonymousplanet.auth.exception.verification;

import com.nova.anonymousplanet.auth.exception.AuthErrorCode;
import com.nova.anonymousplanet.core.exception.NovaApplicationException;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.exception.verification
 * fileName : VerificationRequestLimitException
 * author : Jinhong Min
 * date : 2026-12-23
 * description : 인증번호 요청이 너무 잦음 (429, AUTH-429-01)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-23      Jinhong Min      최초 생성
 * ==============================================
 */
public class VerificationRequestLimitException extends NovaApplicationException {

    public VerificationRequestLimitException() {
        super(AuthErrorCode.VERIFICATION_REQUEST_LIMIT_EXCEEDED);
    }
}
