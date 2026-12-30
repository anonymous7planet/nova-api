package com.nova.anonymousplanet.member.exception.inquiry;

import com.nova.anonymousplanet.member.exception.MemberErrorCode;
import com.nova.anonymousplanet.core.exception.NovaApplicationException;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.exception.inquiry
 * fileName : GuestInquiryLookupLimitException
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 비회원 문의의 비밀번호를 여러 번 틀려 잠시 막았을 때 (AUTH-429-03)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
public class GuestInquiryLookupLimitException extends NovaApplicationException {

    public GuestInquiryLookupLimitException() {
        super(MemberErrorCode.GUEST_INQUIRY_LOOKUP_LIMIT_EXCEEDED);
    }
}
