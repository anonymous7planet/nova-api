package com.nova.anonymousplanet.auth.member.socket;

import com.nova.anonymousplanet.auth.member.constant.ChatSignalTypeCode;

import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.socket
 * fileName : ChatSignal
 * author : Jinhong Min
 * date : 2026-12-26
 * description : 채팅방에 일어난 일을 알리는 신호. 대화 내용은 넣지 않는다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-26      Jinhong Min      최초 생성
 * ==============================================
 */
public record ChatSignal(
        ChatSignalTypeCode type,
        Long roomId,
        List<Long> userIds    // 받을 회원. 앱에는 보내지 않는다
) {
}
