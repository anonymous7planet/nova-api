package com.nova.anonymousplanet.security.activity;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.security.activity
 * fileName : AdminActivity
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 관리자 활동 기록에 남길 이름. /v1/admin/** 은 없어도 기록되고(이름은 메서드 이름), 그 밖의 API 는 붙인 것만 기록된다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
@Documented
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface AdminActivity {

    /** 찾을 때 쓰는 코드 (예: MEMBER_SUSPEND). 저장된 기록과 이어지므로 바꾸지 않는다 */
    String code();

    /** 화면에 보이는 이름 (예: 회원 정지) */
    String name();
}
