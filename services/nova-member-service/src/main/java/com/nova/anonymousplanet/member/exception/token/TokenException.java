package com.nova.anonymousplanet.member.exception.token;

import com.nova.anonymousplanet.member.exception.MemberErrorCode;
import com.nova.anonymousplanet.core.constant.error.ErrorCode;
import com.nova.anonymousplanet.core.exception.category.UnauthorizedException;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.exception.token
 * fileName : TokenException
 * author : Jinhong Min
 * date : 2026-02-28
 * description :
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-02-28      Jinhong Min      최초 생성
 * 2026-12-08      Jinhong Min      HTTP 상태별 예외 계층으로 상속 구조 변경
 * ==============================================
 */
public class TokenException extends UnauthorizedException {

    public TokenException() {
        this(MemberErrorCode.TOKEN_INVALID);
    }

    protected TokenException(ErrorCode errorCode) {
        super(errorCode);
    }
}
