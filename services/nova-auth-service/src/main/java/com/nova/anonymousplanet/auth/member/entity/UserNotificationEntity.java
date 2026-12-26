package com.nova.anonymousplanet.auth.member.entity;

import com.nova.anonymousplanet.auth.member.constant.MemberModeCode;
import com.nova.anonymousplanet.auth.member.constant.NotificationTypeCode;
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
 * fileName : UserNotificationEntity
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 회원 알림. 종류와 번호만 저장하고 문장은 저장하지 않는다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
@Entity
@Table(name = "tb_user_notification",
        indexes = {
                @Index(name = "idx_user_notification_user", columnList = "user_id, notification_id"),
                @Index(name = "idx_user_notification_actor", columnList = "actor_user_id"),
                @Index(name = "idx_user_notification_notified_at", columnList = "notified_at")
        })
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UserNotificationEntity extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "notification_id")
    private Long id;

    @Column(name = "user_id", nullable = false, updatable = false, comment = "알림을 받는 회원 ID")
    private Long userId;

    @Column(name = "type_code", nullable = false, updatable = false, length = 30, comment = "알림 종류")
    private NotificationTypeCode type;

    @Column(name = "mode_code", updatable = false, length = 20, comment = "모드 (계정 알림은 NULL)")
    private MemberModeCode mode;

    @Column(name = "actor_user_id", updatable = false, comment = "알림을 생기게 한 회원 ID (없으면 NULL)")
    private Long actorUserId;

    @Column(name = "reference_id", updatable = false, comment = "관련 번호 (종류에 따라 친구 요청, 채팅방, 제재 번호)")
    private Long referenceId;

    @Column(name = "notified_at", nullable = false, updatable = false, comment = "알림이 생긴 일시")
    private LocalDateTime notifiedAt;

    @Column(name = "read_at", comment = "읽은 일시")
    private LocalDateTime readAt;

    public static UserNotificationEntity create(Long userId, NotificationTypeCode type, MemberModeCode mode, Long actorUserId, Long referenceId, LocalDateTime now) {
        UserNotificationEntity notification = new UserNotificationEntity();
        notification.userId = userId;
        notification.type = type;
        notification.mode = mode;
        notification.actorUserId = actorUserId;
        notification.referenceId = referenceId;
        notification.notifiedAt = now;
        return notification;
    }
}
