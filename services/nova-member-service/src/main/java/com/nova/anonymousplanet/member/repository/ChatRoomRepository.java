package com.nova.anonymousplanet.member.repository;

import com.nova.anonymousplanet.member.constant.MemberModeCode;
import com.nova.anonymousplanet.member.entity.ChatRoomEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.repository
 * fileName : ChatRoomRepository
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 채팅방 조회
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
public interface ChatRoomRepository extends JpaRepository<ChatRoomEntity, Long> {

    /** 이 모드의 닫히지 않은 내 채팅방. 최근에 대화한 순 */
    @Query("select r from ChatRoomEntity r where r.mode = :mode and (r.user1Id = :userId or r.user2Id = :userId) and r.closedAt is null order by r.lastActiveAt desc, r.id desc")
    List<ChatRoomEntity> findOpen(@Param("mode") MemberModeCode mode, @Param("userId") Long userId);

    /** 두 회원의 채팅방. 모드마다 하나씩이다. user1Id 가 작은 번호다 */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<ChatRoomEntity> findByUser1IdAndUser2Id(Long user1Id, Long user2Id);

    /** 말이 없는 지 since 이상 지난, 지금 친구인 소개팅·맞선 채팅방 번호 */
    @Query("""
            select r.id from ChatRoomEntity r where r.mode = com.nova.anonymousplanet.member.constant.MemberModeCode.DATING
              and r.closedAt is null and r.silentSince <= :since
              and exists (select 1 from FriendRequestEntity f where f.mode = r.mode
                and f.status = com.nova.anonymousplanet.member.constant.FriendRequestStatusCode.ACCEPTED
                and (f.requesterUserId = r.user1Id and f.receiverUserId = r.user2Id or f.requesterUserId = r.user2Id and f.receiverUserId = r.user1Id))
            """)
    List<Long> findSilent(@Param("since") LocalDateTime since);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from ChatRoomEntity r where r.id = :roomId")
    Optional<ChatRoomEntity> findForUpdate(@Param("roomId") Long roomId);
}
