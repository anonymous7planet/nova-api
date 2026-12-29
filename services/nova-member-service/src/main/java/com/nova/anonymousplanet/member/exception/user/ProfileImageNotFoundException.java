package com.nova.anonymousplanet.member.exception.user;

import com.nova.anonymousplanet.member.exception.MemberErrorCode;
import com.nova.anonymousplanet.core.exception.category.NotFoundException;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.exception.user
 * fileName : ProfileImageNotFoundException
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
public class ProfileImageNotFoundException extends NotFoundException {

    public ProfileImageNotFoundException() {
        super(MemberErrorCode.PROFILE_IMAGE_NOT_FOUND);
    }
}
