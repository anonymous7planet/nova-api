package com.nova.anonymousplanet.security.permission;

import com.nova.anonymousplanet.core.constant.error.CommonErrorCode;
import com.nova.anonymousplanet.core.exception.category.ForbiddenException;
import com.nova.anonymousplanet.security.context.UserInfo;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.security.permission
 * fileName : AdminPermissions
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 매니저보다 높은 권한이 필요한 관리자 기능의 권한 검사. 모자라면 403. (매니저 이상인지는 NovaAdminAccessInterceptor 가 먼저 본다)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class AdminPermissions {

    /** 최고관리자만 (시스템 메뉴: 가입 인원 제한, 공통 코드, 관리자 계정, 관리자 인원 제한, 활동 기록) */
    public static void requireSuperAdmin(UserInfo operator) {
        require(operator != null && operator.isSuperAdmin());
    }

    /** 관리자 이상 (회원 정지 등) */
    public static void requireAdmin(UserInfo operator) {
        require(operator != null && operator.isAdminOrAbove());
    }

    private static void require(boolean allowed) {
        if (!allowed) {
            throw new ForbiddenException(CommonErrorCode.AUTH_FORBIDDEN);
        }
    }
}
