package com.nova.anonymousplanet.auth.service;

import com.nova.anonymousplanet.core.constant.GenderCode;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.service
 * fileName : LoginProfileProvider
 * author : Jinhong Min
 * date : 2026-12-15
 * description :
 * 로그인 응답에 넣을 프로필 정보를 주는 쪽. 공통 로그인 코드가 프로필 엔티티를 직접 알지 않게 한다.
 * 구현이 없어도 로그인은 되고, 그 값만 비어 나간다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-15      Jinhong Min      최초 생성
 * ==============================================
 */
public interface LoginProfileProvider {

    /** 성별. 프로필이 없으면 null */
    GenderCode findGender(Long userId);
}
