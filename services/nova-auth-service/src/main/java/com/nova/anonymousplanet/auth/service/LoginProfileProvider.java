package com.nova.anonymousplanet.auth.service;

import com.nova.anonymousplanet.core.constant.GenderCode;

/**
 * 로그인 응답에 넣을 프로필 정보를 주는 쪽. 공통 로그인 코드가 프로필 엔티티를 직접 알지 않게 한다.
 * 구현이 없어도 로그인은 되고, 그 값만 비어 나간다.
 */
public interface LoginProfileProvider {

    /** 성별. 프로필이 없으면 null */
    GenderCode findGender(Long userId);
}
