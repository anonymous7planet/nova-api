package com.nova.anonymousplanet.security.activity;

import com.nova.anonymousplanet.core.model.activity.ActivityChange;
import com.nova.anonymousplanet.security.context.UserInfo;

import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.security.activity
 * fileName : AdminActivityRecord
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 끝난 관리자 요청 하나
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
public record AdminActivityRecord(
        UserInfo user,        // 게이트웨이가 인증한 사용자 (로그인·로그아웃은 null 일 수 있다)
        String loginId,       // 관리자 로그인에 입력한 아이디
        String ownerUuid,     // refresh 토큰으로 확인한 계정 (로그아웃)
        String action,
        String actionName,
        String target,
        String reason,
        List<ActivityChange> changes,
        String method,
        String path,
        int status,
        String errorCode,
        String ipAddress
) {
}
