package com.nova.anonymousplanet.auth.service;

import com.nova.anonymousplanet.auth.dto.v1.AdminActivityDto;
import com.nova.anonymousplanet.auth.entity.UserEntity;
import com.nova.anonymousplanet.auth.repository.UserRepository;
import com.nova.anonymousplanet.client.member.MemberInternalClient;
import com.nova.anonymousplanet.client.member.MemberInternalDto;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.service
 * fileName : ActivityMemberSearch
 * author : Jinhong Min
 * date : 2027-01-02
 * description : 활동 기록의 닉네임·이름 조건에 맞는 회원 uuid
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2027-01-02      Jinhong Min      최초 생성
 * ==============================================
 */
@Component
@RequiredArgsConstructor
public class ActivityMemberSearch {

    private final MemberAccountService memberAccountService;
    private final UserRepository userRepository;
    /** 쓸 때 가져온다: Feign 클라이언트는 MVC 설정을 거쳐 만들어져, 바로 주입하면 활동 기록 서비스와 서로를 기다린다 */
    private final ObjectProvider<MemberInternalClient> memberClient;

    /** 두 조건을 함께 주면 둘 다 맞는 회원. 조건이 없으면 null */
    public Set<String> targets(AdminActivityDto.SearchQuery query) {
        Set<String> targets = null;
        if (query.name() != null) {
            List<Long> userIds = memberAccountService.findIdsByName(query.name());
            targets = new HashSet<>(userIds.isEmpty() ? List.<String>of()
                    : userRepository.findAllByIdIn(userIds).stream().map(UserEntity::getUuid).toList());
        }
        if (query.nickname() != null) {
            List<String> found = memberClient.getObject().findByNickname(new MemberInternalDto.NicknameRequest(query.nickname())).userUuids();
            if (targets == null) {
                targets = new HashSet<>(found);
            } else {
                targets.retainAll(found);
            }
        }
        return targets;
    }
}
