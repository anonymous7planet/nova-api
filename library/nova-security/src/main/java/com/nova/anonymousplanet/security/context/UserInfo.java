package com.nova.anonymousplanet.security.context;

import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.security.context
 * fileName : UserInfo
 * author : Jinhong Min
 * date : 2026-02-02
 * description :
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-02-02      Jinhong Min      최초 생성
 * ==============================================
 */
public record UserInfo(
        Long userId,
        String userUuid,
        UserRoleCode userRole,
        UserStatusCode userStatus,
        String ipAddress
) {

    /** 최고관리자 */
    public boolean isSuperAdmin() {
        return userRole == UserRoleCode.SYSTEM;
    }

    /** 관리자 이상 (최고관리자·관리자) */
    public boolean isAdminOrAbove() {
        return isSuperAdmin() || userRole == UserRoleCode.ADMIN;
    }

    /** 매니저 이상 (최고관리자·관리자·매니저). 분석가는 들어가지 않는다 */
    public boolean isManagerOrAbove() {
        return isAdminOrAbove() || userRole == UserRoleCode.MANAGER;
    }

    public boolean isUser() {
        return userRole == UserRoleCode.USER;
    }
}
