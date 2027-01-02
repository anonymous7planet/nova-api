package com.nova.anonymousplanet.member.controller.internal;

import com.nova.anonymousplanet.client.member.MemberInternalClient;
import com.nova.anonymousplanet.client.member.MemberInternalDto;
import com.nova.anonymousplanet.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.member.repository.MemberSpecifications;
import com.nova.anonymousplanet.member.repository.UserProfileRepository;
import io.swagger.v3.oas.annotations.Hidden;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.controller.internal
 * fileName : InternalMemberController
 * author : Jinhong Min
 * date : 2027-01-02
 * description : 다른 서비스가 쓰는 회원 API. 밖에서는 부를 수 없다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2027-01-02      Jinhong Min      최초 생성
 * ==============================================
 */
@Hidden
@RestController
@RequestMapping(MemberInternalClient.PATH)
@RequiredArgsConstructor
public class InternalMemberController {

    private final UserProfileRepository userProfileRepository;

    @PostMapping("/search-nickname")
    public MemberInternalDto.UserUuids findByNickname(@RequestBody MemberInternalDto.NicknameRequest request) {
        return new MemberInternalDto.UserUuids(userProfileRepository.findAll(MemberSpecifications.nicknameContains(request.nickname())).stream()
                .map(UserProfileEntity::getUserUuid)
                .toList());
    }
}
