package com.nova.anonymousplanet.core.exception.category;

import com.nova.anonymousplanet.core.constant.error.CommonErrorCode;
import com.nova.anonymousplanet.core.constant.error.ErrorCode;
import com.nova.anonymousplanet.core.exception.NovaApplicationException;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.core.exception.category
 * fileName : ForbiddenException
 * author : Jinhong Min
 * date : 2026-12-08
 * description :
 * [403] 권한 없음·접근 제한 (정지 회원, Gateway 우회 등)
 * - 이 분류에 맞는 HTTP 403 상태의 ErrorCode와 함께 사용한다 (실제 응답 상태는 ErrorCode.status 기준)
 * - 자주 쓰는 상세 예외는 이 클래스를 상속해서 만든다
 * - ErrorCode 상태가 403이 아니면 WARN 로그를 남긴다 (응답은 ErrorCode 상태 기준)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-08      Jinhong Min      최초 생성
 * ==============================================
 */
public class ForbiddenException extends NovaApplicationException {

    /**
     * 범용 403 오류 (CommonErrorCode.FORBIDDEN)
     */
    public ForbiddenException() {
        this(CommonErrorCode.FORBIDDEN);
    }

    public ForbiddenException(ErrorCode errorCode) {
        this(errorCode, null);
    }

    public ForbiddenException(ErrorCode errorCode, Throwable cause) {
        super(errorCode, cause);
        verifyStatus(status -> status == 403, "403");
    }
}
