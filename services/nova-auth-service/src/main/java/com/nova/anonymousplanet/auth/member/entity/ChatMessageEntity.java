package com.nova.anonymousplanet.auth.member.entity;

import com.nova.anonymousplanet.persistence.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.entity
 * fileName : ChatMessageEntity
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 채팅 대화. 내용은 암호화한 값만 저장한다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
@Entity
@Table(name = "tb_chat_message", indexes = @Index(name = "idx_chat_message_room", columnList = "chat_room_id, chat_message_id"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ChatMessageEntity extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "chat_message_id")
    private Long id;

    @Column(name = "chat_room_id", nullable = false, updatable = false, comment = "채팅방 번호")
    private Long roomId;

    @Column(name = "sender_user_id", nullable = false, updatable = false, comment = "보낸 회원 ID")
    private Long senderUserId;

    /** 1,000자를 암호화하면 최대 4,040자다 */
    @Column(updatable = false, length = 5000, comment = "대화 내용 (암호화). 사진이면 NULL")
    private String content;

    @Column(name = "image_key", updatable = false, length = 100, comment = "사진 저장 위치 (서버가 만든 이름). 글이면 NULL")
    private String imageKey;

    @Column(name = "sent_at", nullable = false, updatable = false, comment = "보낸 일시")
    private LocalDateTime sentAt;

    public static ChatMessageEntity text(Long roomId, Long senderUserId, String encryptedContent, LocalDateTime now) {
        ChatMessageEntity message = create(roomId, senderUserId, now);
        message.content = encryptedContent;
        return message;
    }

    public static ChatMessageEntity image(Long roomId, Long senderUserId, String imageKey, LocalDateTime now) {
        ChatMessageEntity message = create(roomId, senderUserId, now);
        message.imageKey = imageKey;
        return message;
    }

    private static ChatMessageEntity create(Long roomId, Long senderUserId, LocalDateTime now) {
        ChatMessageEntity message = new ChatMessageEntity();
        message.roomId = roomId;
        message.senderUserId = senderUserId;
        message.sentAt = now;
        return message;
    }
}
