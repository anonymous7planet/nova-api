package com.nova.anonymousplanet.auth.member.repository;

import com.nova.anonymousplanet.auth.member.entity.ChatMessageEntity;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.repository
 * fileName : ChatMessageRepository
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 채팅 대화 조회
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
public interface ChatMessageRepository extends JpaRepository<ChatMessageEntity, Long> {

    /** 이 번호보다 앞의 대화. 최근 것부터 */
    List<ChatMessageEntity> findByRoomIdAndIdLessThanOrderByIdDesc(Long roomId, Long before, Limit limit);

    /** 이 번호보다 뒤의 대화. 오래된 것부터 */
    List<ChatMessageEntity> findByRoomIdAndIdGreaterThanOrderByIdAsc(Long roomId, Long after, Limit limit);

    /** 채팅방마다 상대가 보낸 안 읽은 대화 수. 없는 채팅방은 나오지 않는다 */
    @Query("""
            select new com.nova.anonymousplanet.auth.member.repository.ChatMessageRepository$Unread(m.roomId, count(m))
            from ChatMessageEntity m join ChatRoomEntity r on r.id = m.roomId
            where r.id in :roomIds and m.senderUserId <> :userId
              and m.id > case when r.user1Id = :userId then r.user1ReadMessageId else r.user2ReadMessageId end
            group by m.roomId
            """)
    List<Unread> countUnread(@Param("userId") Long userId, @Param("roomIds") Collection<Long> roomIds);

    record Unread(Long roomId, Long count) {
    }
}
