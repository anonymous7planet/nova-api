package com.nova.anonymousplanet.member.service;

import com.nova.anonymousplanet.member.constant.FriendRequestStatusCode;
import com.nova.anonymousplanet.member.entity.ChatRoomEntity;
import com.nova.anonymousplanet.member.entity.FriendRequestEntity;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.service
 * fileName : FriendRequestRules
 * author : Jinhong Min
 * date : 2027-01-02
 * description : 친구 요청을 보낼 수 있는지의 조건. 요청 API 와 회원 상세의 canRequest 가 함께 쓴다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2027-01-02      Jinhong Min      최초 생성
 * ==============================================
 */
final class FriendRequestRules {

    private FriendRequestRules() {
    }

    /**
     * 이미 친구이거나, 차단·신고로 대화방이 닫혔거나, 내가 이미 보낸 사이. 친구를 지우기 전에 보낸 요청은 다시 보낼 수 있다.
     *
     * @param room 두 사람의 같은 모드 대화방. 친구가 될 때 생긴다. 없으면 null
     */
    static boolean isSent(Long userId, List<FriendRequestEntity> requests, ChatRoomEntity room) {
        FriendRequestEntity mine = requests.stream().filter(r -> r.getRequesterUserId().equals(userId)).findFirst().orElse(null);
        LocalDateTime deletedAt = room == null ? null
                : requests.stream().map(FriendRequestEntity::getEndedAt).filter(Objects::nonNull).max(Comparator.naturalOrder()).orElse(null);
        boolean sentBeforeDelete = mine != null && deletedAt != null && mine.getRequestedAt().isBefore(deletedAt);
        return requests.stream().anyMatch(r -> r.getStatus() == FriendRequestStatusCode.ACCEPTED)
                || room != null && room.getClosedAt() != null
                || mine != null && !sentBeforeDelete;
    }

    /** 상대가 보내 놓고 기다리는 요청. 있으면 요청을 보내는 것이 수락이 된다 */
    static Optional<FriendRequestEntity> awaited(List<FriendRequestEntity> requests, LocalDateTime now) {
        return requests.stream().filter(r -> r.getStatus() != FriendRequestStatusCode.ENDED && r.isAwaited(now)).findFirst();
    }
}
