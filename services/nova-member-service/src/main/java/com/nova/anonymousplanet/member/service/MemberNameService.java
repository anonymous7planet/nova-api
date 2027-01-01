package com.nova.anonymousplanet.member.service;

import com.nova.anonymousplanet.client.account.AccountInternalClient;
import com.nova.anonymousplanet.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.member.repository.UserProfileRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.service
 * fileName : MemberNameService
 * author : Jinhong Min
 * date : 2027-01-01
 * description : 관리자 응답에 넣을 회원의 가린 이름
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2027-01-01      Jinhong Min      최초 생성
 * ==============================================
 */
@Service
@RequiredArgsConstructor
public class MemberNameService {

    private final UserProfileRepository userProfileRepository;
    private final AccountInternalClient accountClient;

    /** 회원 uuid → 가린 이름. 개인정보를 지운 회원은 들어 있지 않다 */
    public Map<String, String> masked(Collection<String> userUuids) {
        List<String> uuids = userUuids.stream().filter(Objects::nonNull).distinct().toList();
        Map<String, String> result = new HashMap<>();
        if (uuids.isEmpty()) {
            return result;
        }
        List<UserProfileEntity> profiles = userProfileRepository.findByUserUuidIn(uuids);
        if (profiles.isEmpty()) {
            return result;
        }
        Map<Long, String> names = accountClient.getMaskedNames(profiles.stream().map(UserProfileEntity::getId).toList()).names();
        profiles.forEach(profile -> result.put(profile.getUserUuid(), names.get(profile.getId())));
        return result;
    }
}
