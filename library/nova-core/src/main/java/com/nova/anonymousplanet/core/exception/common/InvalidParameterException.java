package com.nova.anonymousplanet.core.exception.common;

import com.nova.anonymousplanet.core.constant.error.CommonErrorCode;
import com.nova.anonymousplanet.core.exception.category.BadRequestException;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.core.exception.domain.common
 * fileName : InvalidParameterException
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
public class InvalidParameterException extends BadRequestException {

    public InvalidParameterException() {
        super(CommonErrorCode.INVALID_PARAMETER);
    }
}
