package com.nova.anonymousplanet.member.exception.user;

import com.nova.anonymousplanet.member.exception.MemberErrorCode;
import com.nova.anonymousplanet.core.exception.category.BadRequestException;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.exception.user
 * fileName : ProfileImageCountException
 * author : Jinhong Min
 * date : 2026-12-22
 * description : 프로필 사진 개수가 맞지 않음 (400)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-22      Jinhong Min      최초 생성
 * ==============================================
 */
public class ProfileImageCountException extends BadRequestException {

    public ProfileImageCountException() {
        super(MemberErrorCode.PROFILE_IMAGE_COUNT);
    }
}
