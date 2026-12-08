package com.nova.anonymousplanet.auth.exception.token;

import com.nova.anonymousplanet.auth.exception.AuthErrorCode;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.core.exception.domain.auth
 * fileName : ExpiredTokenException
 * author : Jinhong Min
 * date : 2026-02-14
 * description :
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-02-14      Jinhong Min      최초 생성
 * 2026-12-08      Jinhong Min      HTTP 상태별 예외 계층으로 상속 구조 변경
 * ==============================================
 */
public class ExpiredTokenException extends TokenException {

    public ExpiredTokenException() {
        super(AuthErrorCode.TOKEN_EXPIRED);
    }
}
