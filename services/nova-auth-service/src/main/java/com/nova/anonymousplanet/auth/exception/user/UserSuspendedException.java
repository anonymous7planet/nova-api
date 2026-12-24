package com.nova.anonymousplanet.auth.exception.user;

import com.nova.anonymousplanet.auth.exception.AuthErrorCode;
import com.nova.anonymousplanet.core.exception.category.ForbiddenException;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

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

    private static final DateTimeFormatter UNTIL = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    /**
     * 기간이 있는 정지(제재)는 종료일과 위반 항목을 알려 준다.
     * 기간이 없는 정지의 사유는 관리자가 적은 메모라 알려 주지 않는다
     */
    public UserSuspendedException(LocalDateTime until, String reason) {
        super(until == null ? AuthErrorCode.USER_SUSPENDED : AuthErrorCode.USER_SUSPENDED_UNTIL);
        if (until != null) {
            messageArgs(until.format(UNTIL), reason);
        }
    }
}
