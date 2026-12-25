package com.nova.anonymousplanet.auth.member.repository;

import com.nova.anonymousplanet.auth.member.entity.ChatRoomEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.repository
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

    /** 닫히지 않은 내 채팅방. 최근에 대화한 순 */
    @Query("select r from ChatRoomEntity r where (r.user1Id = :userId or r.user2Id = :userId) and r.closedAt is null order by r.lastActiveAt desc, r.id desc")
    List<ChatRoomEntity> findOpen(@Param("userId") Long userId);

    /** user1Id 가 작은 번호다 */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<ChatRoomEntity> findByUser1IdAndUser2Id(Long user1Id, Long user2Id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from ChatRoomEntity r where r.id = :roomId")
    Optional<ChatRoomEntity> findForUpdate(@Param("roomId") Long roomId);
}
