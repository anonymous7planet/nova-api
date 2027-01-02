package com.nova.anonymousplanet.client.member;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.client.member
 * fileName : MemberInternalClient
 * author : Jinhong Min
 * date : 2027-01-02
 * description : member 서비스의 내부 API. 닉네임은 member 만 안다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2027-01-02      Jinhong Min      최초 생성
 * ==============================================
 */
@FeignClient(name = "nova-member-service", contextId = "memberInternalClient", path = MemberInternalClient.PATH)
public interface MemberInternalClient {

    String PATH = "/internal/v1/members";

    /** 닉네임에 이 글자가 들어간 회원의 uuid */
    @PostMapping("/search-nickname")
    MemberInternalDto.UserUuids findByNickname(@RequestBody MemberInternalDto.NicknameRequest request);
}
