package com.nova.anonymousplanet.auth.exception.user;

import com.nova.anonymousplanet.auth.exception.AuthErrorCode;
import com.nova.anonymousplanet.core.exception.category.BadRequestException;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.exception.user
 * fileName : ActivityExportTooLargeException
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 활동 기록 다운로드가 한 번에 받을 수 있는 수를 넘음 (400, AUTH-400-11)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
public class ActivityExportTooLargeException extends BadRequestException {

    public ActivityExportTooLargeException() {
        super(AuthErrorCode.ACTIVITY_EXPORT_TOO_LARGE);
    }
}
