package com.nova.anonymousplanet.auth.member.service;

import com.nova.anonymousplanet.auth.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.auth.member.repository.UserProfileRepository;
import com.nova.anonymousplanet.auth.service.LoginProfileProvider;
import com.nova.anonymousplanet.core.constant.GenderCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.service
 * fileName : MemberLoginProfileProvider
 * author : Jinhong Min
 * date : 2026-12-15
 * description : 로그인 응답에 예시 프로필의 성별을 넣어 준다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-15      Jinhong Min      최초 생성
 * ==============================================
 */
@Component
@RequiredArgsConstructor
public class MemberLoginProfileProvider implements LoginProfileProvider {

    private final UserProfileRepository userProfileRepository;

    @Override
    public GenderCode findGender(Long userId) {
        return userProfileRepository.findById(userId).map(UserProfileEntity::getGender).orElse(null);
    }
}
