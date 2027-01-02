package com.nova.anonymousplanet.member.service;

import com.nova.anonymousplanet.client.account.AccountInternalClient;
import com.nova.anonymousplanet.client.account.AccountInternalDto;
import com.nova.anonymousplanet.member.repository.MemberSpecifications;

import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.service
 * fileName : MemberKeyword
 * author : Jinhong Min
 * date : 2027-01-02
 * description : 목록의 닉네임·이름 조건을 쿼리에 넣을 값으로 바꾼다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2027-01-02      Jinhong Min      최초 생성
 * ==============================================
 */
/**
 * @param nickname like 에 넣을 모양. null 이면 조건 없음
 * @param byName   이름 조건이 있는지
 * @param userIds  이름이 맞는 회원. 조건이 없거나 맞는 회원이 없으면 아무도 아닌 번호 하나 (빈 in 조건을 피한다)
 */
record MemberKeyword(String nickname, boolean byName, List<Long> userIds) {

    private static final List<Long> NOBODY = List.of(-1L);

    static MemberKeyword of(AccountInternalClient accountClient, String nickname, String name) {
        String pattern = nickname == null || nickname.isBlank() ? null : MemberSpecifications.containsPattern(nickname);
        if (name == null || name.isBlank()) {
            return new MemberKeyword(pattern, false, NOBODY);
        }
        List<Long> found = accountClient.findByName(new AccountInternalDto.NameRequest(name)).userIds();
        return new MemberKeyword(pattern, true, found.isEmpty() ? NOBODY : found);
    }
}
