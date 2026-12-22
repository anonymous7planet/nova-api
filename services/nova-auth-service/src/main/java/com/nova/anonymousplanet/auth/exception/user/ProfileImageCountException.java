package com.nova.anonymousplanet.auth.exception.user;

import com.nova.anonymousplanet.auth.exception.AuthErrorCode;
import com.nova.anonymousplanet.core.exception.category.BadRequestException;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.exception.user
 * fileName : ProfileImageCountException
 * author : Jinhong Min
 * date : 2026-12-22
 * description : 프로필 사진 개수가 3~5장이 아님 (400)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-22      Jinhong Min      최초 생성
 * ==============================================
 */
public class ProfileImageCountException extends BadRequestException {

    public ProfileImageCountException() {
        super(AuthErrorCode.PROFILE_IMAGE_COUNT);
    }
}
