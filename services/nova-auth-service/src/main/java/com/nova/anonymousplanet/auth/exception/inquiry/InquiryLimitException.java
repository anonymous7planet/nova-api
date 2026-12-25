package com.nova.anonymousplanet.auth.exception.inquiry;

import com.nova.anonymousplanet.auth.exception.AuthErrorCode;
import com.nova.anonymousplanet.core.exception.NovaApplicationException;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.exception.inquiry
 * fileName : InquiryLimitException
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 하루에 할 수 있는 문의 수를 넘었을 때의 예외
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
public class InquiryLimitException extends NovaApplicationException {

    public InquiryLimitException() {
        super(AuthErrorCode.INQUIRY_LIMIT_EXCEEDED);
    }
}
