package com.nova.anonymousplanet.auth.member.entity;

import com.nova.anonymousplanet.auth.member.constant.MemberModeCode;
import com.nova.anonymousplanet.persistence.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.entity
 * fileName : ChatRoomEntity
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 채팅방. 두 회원당 하나이고, 친구가 되면 생긴다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
@Entity
@Table(name = "tb_chat_room",
        uniqueConstraints = @UniqueConstraint(name = "uk_chat_room_users", columnNames = {"user1_id", "user2_id", "mode_code"}),
        indexes = @Index(name = "idx_chat_room_user2", columnList = "user2_id"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ChatRoomEntity extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "chat_room_id")
    private Long id;

    @Column(name = "mode_code", nullable = false, updatable = false, length = 20, comment = "모드 (FRIEND 친구찾기, DATING 소개팅/맞선)")
    private MemberModeCode mode;

    @Column(name = "user1_id", nullable = false, updatable = false, comment = "회원 ID (둘 중 작은 번호)")
    private Long user1Id;

    @Column(name = "user2_id", nullable = false, updatable = false, comment = "회원 ID (둘 중 큰 번호)")
    private Long user2Id;

    @Column(name = "user1_read_message_id", nullable = false, comment = "user1 이 읽은 마지막 대화 번호 (없으면 0)")
    private long user1ReadMessageId;

    @Column(name = "user2_read_message_id", nullable = false, comment = "user2 가 읽은 마지막 대화 번호 (없으면 0)")
    private long user2ReadMessageId;

    @Column(name = "last_message_id", nullable = false, comment = "마지막 대화 번호 (없으면 0)")
    private long lastMessageId;

    @Column(name = "last_active_at", nullable = false, comment = "마지막 대화 일시 (없으면 친구가 된 일시)")
    private LocalDateTime lastActiveAt;

    @Column(name = "closed_at", comment = "차단·신고로 닫힌 일시. 닫히면 양쪽 모두 볼 수 없다")
    private LocalDateTime closedAt;

    public static ChatRoomEntity open(MemberModeCode mode, Long userId, Long otherUserId, LocalDateTime now) {
        ChatRoomEntity room = new ChatRoomEntity();
        room.mode = mode;
        room.user1Id = Math.min(userId, otherUserId);
        room.user2Id = Math.max(userId, otherUserId);
        room.lastActiveAt = now;
        return room;
    }

    /** 이 회원이 볼 수 있는 열린 채팅방인지 */
    public boolean isOpenTo(Long userId) {
        return closedAt == null && (user1Id.equals(userId) || user2Id.equals(userId));
    }

    public Long partnerOf(Long userId) {
        return user1Id.equals(userId) ? user2Id : user1Id;
    }

    /** 상대가 읽은 마지막 대화 번호 */
    public long readByPartnerOf(Long userId) {
        return user1Id.equals(userId) ? user2ReadMessageId : user1ReadMessageId;
    }

    public void sent(Long messageId, LocalDateTime now) {
        lastMessageId = messageId;
        lastActiveAt = now;
    }

    /** 여기까지 읽음. 뒤로 돌아가지 않고, 마지막 대화보다 큰 번호는 마지막 대화까지로 본다. 더 읽은 것이 있으면 true */
    public boolean read(Long userId, long messageId) {
        long read = Math.min(messageId, lastMessageId);
        if (read <= readByPartnerOf(partnerOf(userId))) {
            return false;
        }
        if (user1Id.equals(userId)) {
            user1ReadMessageId = read;
        } else {
            user2ReadMessageId = read;
        }
        return true;
    }

    public void close(LocalDateTime now) {
        if (closedAt == null) {
            closedAt = now;
        }
    }
}
