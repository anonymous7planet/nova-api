package com.nova.anonymousplanet.core.exception.category;

import com.nova.anonymousplanet.core.constant.error.CommonErrorCode;
import com.nova.anonymousplanet.core.constant.error.ErrorCode;
import com.nova.anonymousplanet.core.exception.NovaApplicationException;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.core.exception.category
 * fileName : ServerException
 * author : Jinhong Min
 * date : 2026-12-08
 * description :
 * [500] 서버 내부 장애 (DB·인프라·외부 연동 실패 등, 원인 예외 포함 권장)
 * - 이 분류에 맞는 HTTP 500 상태의 ErrorCode와 함께 사용한다 (실제 응답 상태는 ErrorCode.status 기준)
 * - 자주 쓰는 상세 예외는 이 클래스를 상속해서 만든다
 * - ErrorCode 상태가 5xx이 아니면 WARN 로그를 남긴다 (응답은 ErrorCode 상태 기준)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-08      Jinhong Min      최초 생성
 * ==============================================
 */
public class ServerException extends NovaApplicationException {

    /**
     * 범용 500 오류 (CommonErrorCode.INTERNAL_SERVER_ERROR)
     */
    public ServerException() {
        this(CommonErrorCode.INTERNAL_SERVER_ERROR);
    }

    public ServerException(ErrorCode errorCode) {
        this(errorCode, null);
    }

    public ServerException(ErrorCode errorCode, Throwable cause) {
        super(errorCode, cause);
        verifyStatus(status -> status >= 500, "5xx");
    }
}
