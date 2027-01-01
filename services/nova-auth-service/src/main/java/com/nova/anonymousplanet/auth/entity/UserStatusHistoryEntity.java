package com.nova.anonymousplanet.auth.entity;

import com.nova.anonymousplanet.core.constant.UserStatusCode;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.entity
 * fileName : UserStatusHistoryEntity
 * author : Jinhong Min
 * date : 2027-01-01
 * description : 회원 상태 이력 한 줄. 고치지 않는다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2027-01-01      Jinhong Min      최초 생성
 * ==============================================
 */
@Getter
@Entity
@Table(name = "tb_user_status_history")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UserStatusHistoryEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "history_id")
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "from_status", length = 10)
    private UserStatusCode fromStatus;

    @Column(name = "to_status", length = 10, nullable = false)
    private UserStatusCode toStatus;

    @Column(name = "reason", length = 500)
    private String reason;

    @Column(name = "actor_user_id")
    private Long actorUserId;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    public UserStatusHistoryEntity(Long userId, UserStatusCode fromStatus, UserStatusCode toStatus, String reason, Long actorUserId, LocalDateTime createdAt) {
        this.userId = userId;
        this.fromStatus = fromStatus;
        this.toStatus = toStatus;
        this.reason = reason;
        this.actorUserId = actorUserId;
        this.createdAt = createdAt;
    }
}
