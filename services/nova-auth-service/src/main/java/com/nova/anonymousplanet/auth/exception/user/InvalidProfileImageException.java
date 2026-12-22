package com.nova.anonymousplanet.auth.exception.user;

import com.nova.anonymousplanet.auth.exception.AuthErrorCode;
import com.nova.anonymousplanet.core.exception.category.BadRequestException;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.exception.user
 * fileName : InvalidProfileImageException
 * author : Jinhong Min
 * date : 2026-12-22
 * description : JPEG·PNG가 아니거나 깨진 사진 (400)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-22      Jinhong Min      최초 생성
 * ==============================================
 */
public class InvalidProfileImageException extends BadRequestException {

    public InvalidProfileImageException() {
        super(AuthErrorCode.PROFILE_IMAGE_INVALID);
    }
}
