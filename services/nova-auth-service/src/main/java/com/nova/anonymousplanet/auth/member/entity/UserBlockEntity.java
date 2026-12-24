package com.nova.anonymousplanet.auth.member.entity;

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

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.entity
 * fileName : UserBlockEntity
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 회원 차단. 어느 쪽이 차단했든 서로 소개되지 않는다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
@Entity
@Table(name = "tb_user_block",
        uniqueConstraints = @UniqueConstraint(name = "uk_user_block_user_target", columnNames = {"user_id", "target_user_id"}),
        indexes = @Index(name = "idx_user_block_target", columnList = "target_user_id"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UserBlockEntity extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "block_id")
    private Long id;

    @Column(name = "user_id", nullable = false, updatable = false, comment = "차단한 회원 ID")
    private Long userId;

    @Column(name = "target_user_id", nullable = false, updatable = false, comment = "차단당한 회원 ID")
    private Long targetUserId;

    public static UserBlockEntity create(Long userId, Long targetUserId) {
        UserBlockEntity block = new UserBlockEntity();
        block.userId = userId;
        block.targetUserId = targetUserId;
        return block;
    }
}
