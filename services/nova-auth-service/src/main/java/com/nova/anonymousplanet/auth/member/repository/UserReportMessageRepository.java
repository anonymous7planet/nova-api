package com.nova.anonymousplanet.auth.member.repository;

import com.nova.anonymousplanet.auth.member.entity.UserReportMessageEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.repository
 * fileName : UserReportMessageRepository
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 신고 증거 대화 저장·조회
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
public interface UserReportMessageRepository extends JpaRepository<UserReportMessageEntity, Long> {

    /** 두 회원의 최근 대화를 신고에 복사한다. 이미 닫힌 채팅방의 대화도 넣는다. user1Id 가 작은 번호다 */
    @Modifying(flushAutomatically = true)
    @Query(nativeQuery = true, value = """
            insert into tb_user_report_message (report_id, chat_message_id, sender_user_id, content, image_key, sent_at, created_at, modified_at)
            select :reportId, m.chat_message_id, m.sender_user_id, m.content, m.image_key, m.sent_at, now(6), now(6)
            from tb_chat_message m join tb_chat_room r on r.chat_room_id = m.chat_room_id
            where r.user1_id = :user1Id and r.user2_id = :user2Id
            order by m.chat_message_id desc limit 50
            """)
    int copyRecent(@Param("reportId") Long reportId, @Param("user1Id") Long user1Id, @Param("user2Id") Long user2Id);

    long countByReportId(Long reportId);

    /** 오래된 것부터 */
    List<UserReportMessageEntity> findByReportIdOrderByChatMessageIdAsc(Long reportId);

    Optional<UserReportMessageEntity> findByReportIdAndChatMessageId(Long reportId, Long chatMessageId);
}
