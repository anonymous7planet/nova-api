package com.nova.anonymousplanet.client.member;

import com.nova.anonymousplanet.core.dto.InternalPayload;

import java.util.List;
import java.util.Objects;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.client.member
 * fileName : MemberInternalDto
 * author : Jinhong Min
 * date : 2027-01-02
 * description : member 내부 API 의 요청·응답
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2027-01-02      Jinhong Min      최초 생성
 * ==============================================
 */
public record MemberInternalDto() {

    public record NicknameRequest(String nickname) {

        public NicknameRequest {
            Objects.requireNonNull(nickname, "nickname");
        }
    }

    public record UserUuids(List<String> userUuids) implements InternalPayload {
    }
}
