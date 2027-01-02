package com.nova.anonymousplanet.auth.exception.user;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import com.nova.anonymousplanet.auth.exception.AuthErrorCode;
import com.nova.anonymousplanet.core.exception.category.ForbiddenException;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.exception.user
 * fileName : RejoinRestrictedException
 * author : Jinhong Min
 * date : 2026-12-22
 * description : 탈퇴한 계정과 같은 정보로 다시 가입할 수 없음 (403, AUTH-403-01)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-22      Jinhong Min      최초 생성
 * ==============================================
 */
public class RejoinRestrictedException extends ForbiddenException {

    private static final DateTimeFormatter UNTIL = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    public RejoinRestrictedException() {
        super(AuthErrorCode.REJOIN_RESTRICTED);
    }

    /** 기간이 지나면 가입할 수 있는 경우. 언제부터인지 알려 준다 */
    public RejoinRestrictedException(LocalDateTime rejoinableAt) {
        super(AuthErrorCode.REJOIN_RESTRICTED_UNTIL);
        messageArgs(rejoinableAt.format(UNTIL));
    }
}
