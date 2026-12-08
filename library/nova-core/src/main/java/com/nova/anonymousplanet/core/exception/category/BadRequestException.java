package com.nova.anonymousplanet.core.exception.category;

import com.nova.anonymousplanet.core.constant.error.CommonErrorCode;
import com.nova.anonymousplanet.core.constant.error.ErrorCode;
import com.nova.anonymousplanet.core.exception.NovaApplicationException;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.core.exception.category
 * fileName : BadRequestException
 * author : Jinhong Min
 * date : 2026-12-08
 * description :
 * [400] 잘못된 요청 (입력값·비즈니스 규칙 위반)
 * - 이 분류에 맞는 HTTP 400 상태의 ErrorCode와 함께 사용한다 (실제 응답 상태는 ErrorCode.status 기준)
 * - 자주 쓰는 상세 예외는 이 클래스를 상속해서 만든다
 * - ErrorCode 상태가 400이 아니면 WARN 로그를 남긴다 (응답은 ErrorCode 상태 기준)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-08      Jinhong Min      최초 생성
 * ==============================================
 */
public class BadRequestException extends NovaApplicationException {

    /**
     * 범용 400 오류 (CommonErrorCode.BAD_REQUEST)
     */
    public BadRequestException() {
        this(CommonErrorCode.BAD_REQUEST);
    }

    public BadRequestException(ErrorCode errorCode) {
        this(errorCode, null);
    }

    public BadRequestException(ErrorCode errorCode, Throwable cause) {
        super(errorCode, cause);
        verifyStatus(status -> status == 400, "400");
    }
}
