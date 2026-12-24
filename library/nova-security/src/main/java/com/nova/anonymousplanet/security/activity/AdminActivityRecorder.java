package com.nova.anonymousplanet.security.activity;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.security.activity
 * fileName : AdminActivityRecorder
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 관리자 활동을 남기는 곳. auth 는 DB 에 바로 저장하고, 다른 서비스는 Outbox 로 auth 에 보낸다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
public interface AdminActivityRecorder {

    /** 일반 회원과 누구인지 알 수 없는 요청은 남기지 않는다 */
    void record(AdminActivityRecord activity);
}
