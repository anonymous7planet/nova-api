package com.nova.anonymousplanet.core.exception.category;

import com.nova.anonymousplanet.core.constant.error.CommonErrorCode;
import com.nova.anonymousplanet.core.constant.error.ErrorCode;
import com.nova.anonymousplanet.core.exception.NovaApplicationException;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.core.exception.category
 * fileName : ConflictException
 * author : Jinhong Min
 * date : 2026-12-08
 * description :
 * [409] 중복·상태 충돌
 * - 이 분류에 맞는 HTTP 409 상태의 ErrorCode와 함께 사용한다 (실제 응답 상태는 ErrorCode.status 기준)
 * - 자주 쓰는 상세 예외는 이 클래스를 상속해서 만든다
 * - ErrorCode 상태가 409이 아니면 WARN 로그를 남긴다 (응답은 ErrorCode 상태 기준)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-08      Jinhong Min      최초 생성
 * ==============================================
 */
public class ConflictException extends NovaApplicationException {

    /**
     * 범용 409 오류 (CommonErrorCode.CONFLICT)
     */
    public ConflictException() {
        this(CommonErrorCode.CONFLICT);
    }

    public ConflictException(ErrorCode errorCode) {
        this(errorCode, null);
    }

    public ConflictException(ErrorCode errorCode, Throwable cause) {
        super(errorCode, cause);
        verifyStatus(status -> status == 409, "409");
    }
}
